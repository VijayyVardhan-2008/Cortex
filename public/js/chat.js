async function checkLogin() {

    const { data, error } =
        await supabaseClient.auth.getSession();

    if (error || !data.session) {
        window.location.href = "login.html";
        return;
    }

    console.log("Logged in:", data.session.user.email);
}

async function logout() {

    await supabaseClient.auth.signOut();

    window.location.href = "login.html";
}

checkLogin();