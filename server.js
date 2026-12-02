require("dotenv").config();

const express = require("express");
const path = require("path");
const cors = require("cors");
const multer = require("multer");
const fs = require("fs");
const os = require("os");

const app = express();
const PORT = process.env.PORT || 3000;

// =========================================================
// STARTUP
// =========================================================

console.log("");
console.log("========================================");
console.log("       Cortex'S CHATBOT + Cortex");
console.log("========================================");

console.log(
    "Requesty API:",
    (process.env.REQUESTY_API_KEY && process.env.REQUESTY_MODEL) ? "✅ Loaded" : "❌ Missing key/model"
);

console.log(
    "Groq API:",
    process.env.GROQ_API_KEY ? "✅ Loaded" : "⚠️ Missing"
);

console.log(
    "OpenRouter API:",
    process.env.OPENROUTER_API_KEY ? "✅ Loaded" : "⚠️ Missing"
);

console.log(
    "ElevenLabs API:",
    process.env.ELEVENLABS_API_KEY ? "✅ Loaded" : "❌ Missing"
);

console.log(
    "ElevenLabs Voice ID:",
    process.env.ELEVENLABS_VOICE_ID ? "✅ Loaded" : "❌ Missing"
);

console.log("========================================");
console.log("");

// =========================================================
// CORS
// =========================================================

app.use(
    cors({
        origin: true,
        methods: ["GET", "POST", "OPTIONS"],
        allowedHeaders: ["Content-Type", "Authorization"]
    })
);

// =========================================================
// BODY PARSING
// =========================================================

app.use(express.json({ limit: "20mb" }));
app.use(express.urlencoded({
    extended: true,
    limit: "20mb"
}));

// =========================================================
// FRONTEND
// =========================================================

app.use(express.static(path.join(__dirname, "public")));

// =========================================================
// PWA MANIFEST
// =========================================================

app.get("/manifest.json", (req, res) => {

    const manifestPath =
        path.join(__dirname, "public", "manifest.json");

    if (!fs.existsSync(manifestPath)) {
        return res.status(404).json({
            error: "manifest.json not found"
        });
    }

    res.setHeader(
        "Content-Type",
        "application/manifest+json"
    );

    res.sendFile(manifestPath);
});

// =========================================================
// FILE UPLOAD
// =========================================================

const upload = multer({

    dest: path.join(
        os.tmpdir(),
        "Cortexs-chatbot"
    ),

    limits: {
        fileSize: 10 * 1024 * 1024
    }
});

// =========================================================
// HISTORY HELPERS
// =========================================================

function cleanHistory(history) {

    if (!Array.isArray(history)) {
        return [];
    }

    return history
        .filter(item =>
            item &&
            (
                item.role === "user" ||
                item.role === "assistant"
            ) &&
            typeof item.content === "string" &&
            item.content.trim()
        )
        .slice(-40);
}


function historyForOpenAIStyle(history) {

    return cleanHistory(history).map(item => ({

        role:
            item.role === "assistant"
                ? "assistant"
                : "user",

        content: item.content
    }));
}

function withUserIdentity(messages, email, provider = "") {
    const normalizedEmail =
        typeof email === "string" ? email.trim().slice(0, 254) : "";
    const instructions = [];

    if (provider === "groq") {
        instructions.push(
            "Format replies for a chat screen using clean Markdown. Start with the direct answer, use short paragraphs, add a heading only when it helps, use lists for steps or several items, and put code in fenced code blocks. Avoid wall-of-text replies, excessive blank lines, and unnecessary tables. Keep the answer natural and concise."
        );
    }

    if (/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)) {
        instructions.push(
            `The signed-in user's account email is ${JSON.stringify(normalizedEmail)}. If they ask who they are or which email they used to sign in, tell them this email. Do not guess other personal details.`
        );
    }

    if (!instructions.length) {
        return messages;
    }

    return [
        {
            role: "system",
            content: instructions.join("\n\n")
        },
        ...messages
    ];
}

async function getSignedInUserEmail(req) {
    const authorization = req.get("authorization") || "";
    const token = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
    const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL;
    const supabaseKey = process.env.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY;

    if (!token || !supabaseUrl || !supabaseKey) return "";

    try {
        const response = await fetch(
            `${supabaseUrl.replace(/\/$/, "")}/auth/v1/user`,
            {
                headers: {
                    apikey: supabaseKey,
                    Authorization: `Bearer ${token}`
                }
            }
        );
        if (!response.ok) return "";

        const user = await response.json();
        return typeof user.email === "string" ? user.email : "";
    } catch (error) {
        console.warn("Could not verify the signed-in user's email:", error.message);
        return "";
    }
}

// =========================================================
// Cortex SSML
// =========================================================

function formatCortexSSML(text) {

    const cleanText = String(text)
        .replace(/[*_#`]/g, "")
        .replace(/&/g, "and")
        .replace(/</g, "")
        .replace(/>/g, "")
        .trim();

    return (
        `<speak>` +
        `<voice name="Matthew">` +
        `<prosody pitch="-30%" rate="88%">` +
        `${cleanText}` +
        `</prosody>` +
        `</voice>` +
        `</speak>`
    );
}


// =========================================================
// GROQ CHAT
// =========================================================

async function askGroq(
    message,
    history,
    userEmail = ""
) {

    if (!process.env.GROQ_API_KEY) {

        throw new Error(
            "GROQ_API_KEY is missing."
        );
    }

    const messages = withUserIdentity(
        historyForOpenAIStyle(history),
        userEmail,
        "groq"
    );

    messages.push({

        role: "user",

        content: message
    });

    const response = await fetch(
        "https://api.groq.com/openai/v1/chat/completions",
        {

            method: "POST",

            headers: {

                "Content-Type":
                    "application/json",

                "Authorization":
                    `Bearer ${process.env.GROQ_API_KEY}`
            },

            body: JSON.stringify({

                model:
                    "openai/gpt-oss-120b",

                messages,

                temperature: 0.7
            })
        }
    );

    const data =
        await response.json();

    if (!response.ok) {

        throw new Error(
            data.error?.message ||
            "Groq API request failed."
        );
    }

    return (
        data.choices?.[0]?.message?.content ||
        "Groq returned no response."
    );
}

// =========================================================
// OPENROUTER CHAT
// =========================================================

async function askOpenRouter(
    message,
    history,
    userEmail = ""
) {

    if (!process.env.OPENROUTER_API_KEY) {

        throw new Error(
            "OPENROUTER_API_KEY is missing."
        );
    }

    const messages = withUserIdentity(
        historyForOpenAIStyle(history),
        userEmail
    );

    messages.push({

        role: "user",

        content: message
    });

    const response = await fetch(
        "https://openrouter.ai/api/v1/chat/completions",
        {

            method: "POST",

            headers: {

                "Content-Type":
                    "application/json",

                "Authorization":
                    `Bearer ${process.env.OPENROUTER_API_KEY}`,

                "HTTP-Referer":
                    "https://Cortexs-chatbot.onrender.com",

                "X-Title":
                    "Cortex's Chatbot"
            },

            body: JSON.stringify({

                model:
                    "openrouter/free",

                messages
            })
        }
    );

    const data =
        await response.json();

    if (!response.ok) {

        throw new Error(
            data.error?.message ||
            "OpenRouter API request failed."
        );
    }

    return (
        data.choices?.[0]?.message?.content ||
        "OpenRouter returned no response."
    );
}

// =========================================================
// 🔥 ELEVENLABS Cortex VOICE
// =========================================================

async function askRequesty(message, history, attachments = [], userEmail = "") {
    if (!process.env.REQUESTY_API_KEY) throw new Error("REQUESTY_API_KEY is missing. Add your Requesty key to .env.");
    if (!process.env.REQUESTY_MODEL) throw new Error("REQUESTY_MODEL is missing. Add a model ID from Requesty to .env.");

    const messages = withUserIdentity(
        historyForOpenAIStyle(history),
        userEmail
    );
    let userContent = message || "Please analyze the attached file.";
    if (attachments.length) {
        const content = [{ type: "text", text: userContent }];
        for (const attachment of attachments) {
            if (!attachment.dataUrl) throw new Error(`Attachment data is missing for ${attachment.name || "a file"}. Please attach it again.`);
            if (attachment.mimeType === "application/pdf") {
                content.push({ type: "input_file", filename: attachment.name || "document.pdf", mime_type: attachment.mimeType, file_data: attachment.dataUrl });
            } else if (attachment.mimeType?.startsWith("image/")) {
                content.push({ type: "image_url", image_url: { url: attachment.dataUrl } });
            } else {
                throw new Error("Requesty attachments currently support PDFs and images.");
            }
        }
        userContent = content;
    }

    messages.push({ role: "user", content: userContent });
    const response = await fetch("https://router.requesty.ai/v1/chat/completions", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            "Authorization": `Bearer ${process.env.REQUESTY_API_KEY}`,
            "X-Title": "Cortex Chatbot"
        },
        body: JSON.stringify({ model: process.env.REQUESTY_MODEL, messages, temperature: 0.7 })
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(data.error?.message || data.message || "Requesty API request failed.");
    return data.choices?.[0]?.message?.content || "Requesty returned no response.";
}
app.post("/speak", async (req, res) => {

    try {

        const { text } = req.body;

        if (!text) {

            return res.status(400).json({

                error:
                    "Text is required."
            });
        }

        if (!process.env.ELEVENLABS_API_KEY) {

            return res.status(500).json({

                error:
                    "ELEVENLABS_API_KEY is missing."
            });
        }

        if (!process.env.ELEVENLABS_VOICE_ID) {

            return res.status(500).json({

                error:
                    "ELEVENLABS_VOICE_ID is missing."
            });
        }

        console.log("");
        console.log(
            "🔊 Cortex speaking:",
            text
        );

        const url =
            `https://api.elevenlabs.io/v1/text-to-speech/${process.env.ELEVENLABS_VOICE_ID}`;

        const response =
            await fetch(
                url,
                {

                    method: "POST",

                    headers: {

                        "xi-api-key":
                            process.env.ELEVENLABS_API_KEY,

                        "Content-Type":
                            "application/json"
                    },

                    body: JSON.stringify({

                        text: text,

                        model_id:
                            "eleven_multilingual_v2",

                        voice_settings: {

                            stability:
                                0.55,

                            similarity_boost:
                                0.80,

                            style:
                                0.25,

                            use_speaker_boost:
                                true
                        },

                        output_format:
                            "mp3_44100_128"
                    })
                }
            );

        if (!response.ok) {

            const errorText =
                await response.text();

            console.error(
                "❌ ElevenLabs:",
                errorText
            );

            throw new Error(
                `ElevenLabs error: ${response.status}`
            );
        }

        const audioBuffer =
            Buffer.from(
                await response.arrayBuffer()
            );

        res.setHeader(
            "Content-Type",
            "audio/mpeg"
        );

        res.setHeader(
            "Content-Length",
            audioBuffer.length
        );

        res.send(audioBuffer);

    } catch (error) {

        console.error(
            "❌ Cortex VOICE ERROR:",
            error
        );

        res.status(500).json({

            error:
                error.message ||
                "Voice generation failed."
        });
    }
});

// =========================================================
// FILE UPLOAD
// =========================================================

app.post("/upload", upload.single("file"), (req, res) => {
    if (!req.file) return res.status(400).json({ error: "No file was uploaded." });

    const { mimetype, originalname, size, path: uploadedPath } = req.file;
    try {
        if (mimetype !== "application/pdf" && !mimetype.startsWith("image/")) {
            return res.status(415).json({ error: "Requesty attachments currently support PDFs and images." });
        }
        const base64 = fs.readFileSync(uploadedPath).toString("base64");
        return res.json({
            success: true,
            name: originalname,
            mimeType: mimetype,
            size,
            dataUrl: `data:${mimetype};base64,${base64}`
        });
    } catch (error) {
        console.error("Upload error:", error.message);
        return res.status(500).json({ error: error.message || "File upload failed." });
    } finally {
        try { fs.unlinkSync(uploadedPath); } catch {}
    }
});
// =========================================================
// CHAT ENDPOINT
// =========================================================

app.post(
    "/chat",
    async (req, res) => {

        try {

            const {
                message,
                provider,
                history = [],
                attachments = []
            } = req.body;

            if (
                !message &&
                (
                    !attachments ||
                    attachments.length === 0
                )
            ) {

                return res.status(400).json({

                    error:
                        "Message or attachment is required."
                });
            }

            const selectedProvider =
                provider || "requesty";
            const userEmail = await getSignedInUserEmail(req);

            let reply;

            if (selectedProvider === "requesty") {
                reply = await askRequesty(message || "", history, attachments, userEmail);
            }

            // -------------------------
            // GROQ
            // -------------------------

            else if (
                selectedProvider === "groq"
            ) {

                let groqMessage =
                    message || "";

                if (
                    attachments &&
                    attachments.length > 0
                ) {

                    groqMessage +=
                        `\n\n[The user attached ${attachments.length} file(s).]`;
                }

                reply =
                    await askGroq(
                        groqMessage,
                        history,
                        userEmail
                    );
            }

            // -------------------------
            // OPENROUTER
            // -------------------------

            else if (
                selectedProvider === "openrouter"
            ) {

                let routerMessage =
                    message || "";

                if (
                    attachments &&
                    attachments.length > 0
                ) {

                    routerMessage +=
                        `\n\n[The user attached ${attachments.length} file(s).]`;
                }

                reply =
                    await askOpenRouter(
                        routerMessage,
                        history,
                        userEmail
                    );
            }

            // -------------------------
            // -------------------------
            // REQUESTY
            // -------------------------
            else if (selectedProvider === "requesty") {
                reply = await askRequesty(message || "", history, attachments, userEmail);
            }
            // UNKNOWN PROVIDER
            // -------------------------

            else {

                return res.status(400).json({

                    error:
                        "Unknown AI provider: " +
                        selectedProvider
                });
            }

            console.log(
                `✅ ${selectedProvider} responded`
            );

            return res.json({

                reply,

                provider:
                    selectedProvider,

                success: true
            });

        } catch (error) {

            console.error(
                "❌ AI ERROR:",
                error.message
            );

            return res.status(500).json({

                error:
                    error.message ||
                    "Something went wrong."
            });
        }
    }
);

// =========================================================
// ALEXA ENDPOINT
// =========================================================

app.post("/alexa", async (req, res) => {

    try {

        const request =
            req.body.request;

        if (!request) {

            return res.status(400).json({

                error:
                    "Invalid Alexa payload"
            });
        }

        const requestType =
            request.type;

        console.log(
            `🗣️ Alexa request: ${requestType}`
        );

        // -------------------------
        // LAUNCH
        // -------------------------

        if (
            requestType ===
            "LaunchRequest"
        ) {

            const welcomeMsg =
                "Online and operational, Cortex. How can I assist you today?";

            return res.json({

                version: "1.0",

                response: {

                    outputSpeech: {

                        type: "SSML",

                        ssml:
                            formatCortexSSML(
                                welcomeMsg
                            )
                    },

                    shouldEndSession:
                        false
                }
            });
        }

        // -------------------------
        // INTENT
        // -------------------------

        if (
            requestType ===
            "IntentRequest"
        ) {

            const intentName =
                request.intent?.name;

            console.log(
                `🎯 Intent: ${intentName}`
            );

            let userQuery =
                "Hello Cortex";

            if (
                request.intent?.slots
            ) {

                for (
                    const slotKey
                    of Object.keys(
                        request.intent.slots
                    )
                ) {

                    const value =
                        request.intent
                            .slots[slotKey]
                            ?.value;

                    if (value) {

                        userQuery =
                            value;

                        break;
                    }
                }
            }

            console.log(
                `💬 Alexa query: "${userQuery}"`
            );

            let aiReply =
                `I am processing your request about ${userQuery}, Cortex.`;

            try {

                aiReply = await askRequesty(
                    userQuery,
                    []
                );

            } catch (aiErr) {

                console.error(
                    "❌ Alexa AI error:",
                    aiErr
                );

                aiReply =
                    "Systems nominal, Cortex. I am ready for your next command.";
            }

            return res.json({

                version: "1.0",

                response: {

                    outputSpeech: {

                        type: "SSML",

                        ssml:
                            formatCortexSSML(
                                aiReply
                            )
                    },

                    shouldEndSession:
                        false
                }
            });
        }

        // -------------------------
        // SESSION END
        // -------------------------

        if (
            requestType ===
            "SessionEndedRequest"
        ) {

            return res.json({

                version: "1.0",

                response: {

                    shouldEndSession:
                        true
                }
            });
        }

        return res.json({

            version: "1.0",

            response: {

                outputSpeech: {

                    type: "SSML",

                    ssml:
                        formatCortexSSML(
                            "I am listening, Cortex."
                        )
                },

                shouldEndSession:
                    false
            }
        });

    } catch (error) {

        console.error(
            "❌ ALEXA ERROR:",
            error.message
        );

        return res.json({

            version: "1.0",

            response: {

                outputSpeech: {

                    type: "SSML",

                    ssml:
                        formatCortexSSML(
                            "Core systems operational, Cortex."
                        )
                },

                shouldEndSession:
                    false
            }
        });
    }
});

// =========================================================
// HEALTH CHECK
// =========================================================

app.get("/test", (req, res) => {

    res.json({

        status:
            "Cortex's Chatbot is online",

        Cortex:
            process.env.ELEVENLABS_API_KEY
                ? "Voice engine loaded"
                : "Voice engine missing",

        voice:
            process.env.ELEVENLABS_VOICE_ID
                ? "Voice ID loaded"
                : "Voice ID missing",

        time:
            new Date().toISOString()
    });
});

// =========================================================
// START SERVER
// =========================================================

app.listen(
    PORT,
    () => {

        console.log("");
        console.log(
            `🌐 Server running on port ${PORT}`
        );

        console.log(
            "🤖 Cortex's Chatbot: ONLINE"
        );

        console.log(
            "🧠 Requesty: READY"
        );

        console.log(
            "⚡ Groq: READY"
        );

        console.log(
            "🌐 OpenRouter: READY"
        );

        console.log(
            "🎙️ ElevenLabs Cortex Voice: READY"
        );

        console.log(
            "========================================"
        );

        console.log("");
    }
);
