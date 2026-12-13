// Firebase Configuration & Initialization for CompTasx Web
(function() {
    const firebaseConfig = {
        apiKey: "AIzaSyCsQAiSCdbb5DX6vclEi-R9pggTHfg91MU",
        authDomain: "comptasx-database.firebaseapp.com",
        projectId: "comptasx-database",
        storageBucket: "comptasx-database.firebasestorage.app",
        messagingSenderId: "678452658913",
        appId: "1:678452658913:android:969fe8a3afde1244fa6da0"
    };

    if (typeof firebase === "undefined") {
        console.error("Firebase SDK script not loaded.");
    } else {
        if (!firebase.apps.length) {
            firebase.initializeApp(firebaseConfig);
        }
    }

    const dbInstance = firebase.firestore();
    try {
        dbInstance.enableNetwork().catch(() => {});
    } catch (_) {}

    window.CompTasxFirebase = {
        get app() { return firebase.app(); },
        get auth() { return firebase.auth(); },
        get db() { return dbInstance; },
        config: firebaseConfig
    };
})();
