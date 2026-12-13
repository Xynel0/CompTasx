const objectPrivateAccess = {
    async authenticate({ title, subtitle, passwordConfirmHandler }) {
        return new Promise((resolve) => {
            const modal = document.getElementById("private-access-modal");
            const modalTitle = document.getElementById("private-access-title");
            const modalSubtitle = document.getElementById("private-access-subtitle");
            const passwordInput = document.getElementById("private-access-password");
            const errorMsg = document.getElementById("private-access-error");
            const confirmBtn = document.getElementById("private-access-confirm-btn");
            const cancelBtn = document.getElementById("private-access-cancel-btn");
            const togglePasswordBtn = document.getElementById("private-access-toggle-pw");

            if (!modal) {
                resolve({ success: false, message: "Modal de autenticação não encontrado." });
                return;
            }

            modalTitle.textContent = title || "Lista privada";
            modalSubtitle.textContent = subtitle || "Confirme sua identidade para abrir esta lista";
            passwordInput.value = "";
            errorMsg.textContent = "";
            errorMsg.classList.add("hidden");
            modal.classList.remove("hidden");
            passwordInput.focus();

            let isVisible = false;
            const toggleHandler = () => {
                isVisible = !isVisible;
                passwordInput.type = isVisible ? "text" : "password";
                if (togglePasswordBtn && window.CompTasxModels && window.CompTasxModels.SVGIcons) {
                    togglePasswordBtn.innerHTML = isVisible ? window.CompTasxModels.SVGIcons.visibilityOff : window.CompTasxModels.SVGIcons.visibility;
                }
            };

            if (togglePasswordBtn) {
                togglePasswordBtn.onclick = toggleHandler;
            }

            const cleanup = () => {
                modal.classList.add("hidden");
                confirmBtn.onclick = null;
                cancelBtn.onclick = null;
                if (togglePasswordBtn) togglePasswordBtn.onclick = null;
            };

            cancelBtn.onclick = () => {
                cleanup();
                resolve({ success: false, cancelled: true });
            };

            confirmBtn.onclick = async () => {
                const password = passwordInput.value;
                if (!password) {
                    errorMsg.textContent = "Digite sua senha para confirmar.";
                    errorMsg.classList.remove("hidden");
                    return;
                }

                confirmBtn.disabled = true;
                confirmBtn.textContent = "Verificando...";

                try {
                    const ok = await passwordConfirmHandler(password);
                    confirmBtn.disabled = false;
                    confirmBtn.textContent = "Confirmar";

                    if (ok) {
                        cleanup();
                        resolve({ success: true });
                    } else {
                        errorMsg.textContent = "Senha incorreta. Tente novamente.";
                        errorMsg.classList.remove("hidden");
                    }
                } catch (err) {
                    confirmBtn.disabled = false;
                    confirmBtn.textContent = "Confirmar";
                    errorMsg.textContent = err.message || "Erro de autenticação";
                    errorMsg.classList.remove("hidden");
                }
            };

            passwordInput.onkeydown = (e) => {
                if (e.key === "Enter") confirmBtn.click();
            };
        });
    }
};

window.objectPrivateAccess = objectPrivateAccess;
