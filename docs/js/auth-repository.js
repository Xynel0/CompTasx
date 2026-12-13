class AuthRepository {
    get auth() {
        return firebase.auth();
    }

    get db() {
        return firebase.firestore();
    }

    syntheticEmail(normalizedUsername) {
        return `${normalizedUsername}@comptasx.local`;
    }

    async getActiveProfile() {
        try {
            const user = this.auth.currentUser;
            if (!user) return null;
            const userSnap = await this.db.collection("users").doc(user.uid).get();
            if (!userSnap.exists) return null;
            const data = userSnap.data();
            return {
                uid: user.uid,
                username: data.username || "",
                normalizedUsername: data.normalizedUsername || "",
                createdAt: data.createdAt || 0
            };
        } catch (e) {
            console.error("getActiveProfile error:", e);
            return null;
        }
    }

    async signUpWithUsernameAndPassword(rawUsername, password) {
        const clean = (rawUsername || "").trim();
        const key = clean.toLowerCase();

        if (key.length < 3 || !/^[a-z0-9._-]+$/.test(key)) {
            return { success: false, error: "Use ao menos 3 caracteres (letras, números, ., _ ou -)" };
        }
        if ((password || "").length < 6) {
            return { success: false, error: "A senha deve ter ao menos 6 caracteres" };
        }

        try {
            const authResult = await this.auth.createUserWithEmailAndPassword(this.syntheticEmail(key), password);
            const user = authResult.user;
            if (!user) {
                return { success: false, error: "Falha ao criar sessão" };
            }

            const now = Date.now();
            const usernameRef = this.db.collection("usernames").doc(key);
            const userRef = this.db.collection("users").doc(user.uid);
            const defaultListRef = this.db.collection(`users/${user.uid}/lists`).doc();
            const privateListRef = this.db.collection(`users/${user.uid}/lists`).doc(window.CompTasxModels.PRIVATE_LIST_ID);

            const profile = {
                uid: user.uid,
                username: clean,
                normalizedUsername: key,
                createdAt: now
            };

            try {
                await this.db.runTransaction(async (tx) => {
                    const currentUsername = await tx.get(usernameRef);
                    if (currentUsername.exists) {
                        throw new Error("Nome de usuário já está em uso");
                    }

                    tx.set(usernameRef, { uid: user.uid, username: clean });
                    tx.set(userRef, profile);
                    tx.set(defaultListRef, {
                        id: defaultListRef.id,
                        title: "Geral",
                        createdAt: now
                    });
                    tx.set(privateListRef, {
                        id: window.CompTasxModels.PRIVATE_LIST_ID,
                        title: window.CompTasxModels.PRIVATE_LIST_TITLE,
                        createdAt: now + 1,
                        privateList: true
                    });
                });
            } catch (txError) {
                await user.delete().catch(() => {});
                throw txError;
            }

            return { success: true, profile };
        } catch (e) {
            console.error("signUp error:", e);
            if (e.code === "auth/email-already-in-use" || (e.message && e.message.includes("em uso"))) {
                return { success: false, error: "Nome de usuário já está em uso" };
            }
            return { success: false, error: e.message || "Erro ao cadastrar" };
        }
    }

    async loginWithUsernameAndPassword(rawUsername, password) {
        const clean = (rawUsername || "").trim();
        const key = clean.toLowerCase();

        if (!key) {
            return { success: false, error: "Informe o nome de usuário" };
        }
        if (!password) {
            return { success: false, error: "Informe a senha" };
        }

        try {
            const authResult = await this.auth.signInWithEmailAndPassword(this.syntheticEmail(key), password);
            const user = authResult.user;
            if (!user) {
                return { success: false, error: "Falha na autenticação" };
            }

            const userSnap = await this.db.collection("users").doc(user.uid).get();
            let profile;
            if (userSnap.exists) {
                const data = userSnap.data();
                profile = {
                    uid: user.uid,
                    username: data.username || clean,
                    normalizedUsername: data.normalizedUsername || key,
                    createdAt: data.createdAt || 0
                };
            } else {
                profile = { uid: user.uid, username: clean, normalizedUsername: key, createdAt: 0 };
            }

            return { success: true, profile };
        } catch (e) {
            console.error("login error:", e);
            return { success: false, error: "Usuário ou senha inválidos" };
        }
    }

    async deleteAccount(uid, password) {
        try {
            const user = this.auth.currentUser;
            if (!user) {
                return { success: false, error: "Sessão não encontrada" };
            }
            if (!password || !password.trim()) {
                return { success: false, error: "Informe sua senha para confirmar" };
            }

            const targetUid = uid || user.uid;
            const userRef = this.db.collection("users").doc(targetUid);
            const userSnap = await userRef.get();
            let normalizedKey = null;

            if (userSnap.exists) {
                const data = userSnap.data();
                normalizedKey = (data.normalizedUsername || "").trim().toLowerCase() || null;
            }
            if (!normalizedKey && user.email) {
                normalizedKey = user.email.split("@")[0].trim().toLowerCase() || null;
            }

            const email = user.email || (normalizedKey ? this.syntheticEmail(normalizedKey) : null);
            if (!email) {
                return { success: false, error: "Não foi possível identificar a conta" };
            }

            const credential = firebase.auth.EmailAuthProvider.credential(email, password);
            await user.reauthenticateWithCredential(credential);

            const listsSnap = await userRef.collection("lists").get();
            for (const listDoc of listsSnap.docs) {
                const tasksSnap = await listDoc.ref.collection("tasks").get();
                for (const taskDoc of tasksSnap.docs) {
                    await taskDoc.ref.delete();
                }
                await listDoc.ref.delete();
            }

            try {
                const catsSnap = await userRef.collection("categories").get();
                for (const catDoc of catsSnap.docs) {
                    await catDoc.ref.delete();
                }
            } catch (_) {}

            if (normalizedKey) {
                try {
                    await this.db.collection("usernames").doc(normalizedKey).delete();
                } catch (_) {}
            }

            await userRef.delete();
            await user.delete();
            await this.auth.signOut();

            return { success: true };
        } catch (e) {
            console.error("deleteAccount error:", e);
            if (e.code === "auth/wrong-password" || e.code === "auth/invalid-credential") {
                return { success: false, error: "Senha incorreta" };
            }
            if (e.code === "auth/requires-recent-login") {
                return { success: false, error: "Confirme sua senha novamente para excluir a conta" };
            }
            return { success: false, error: e.message || "Erro ao excluir conta" };
        }
    }

    logout() {
        try {
            return this.auth.signOut();
        } catch (e) {
            console.error("logout error:", e);
        }
    }
}

window.AuthRepository = AuthRepository;
