# CompTasx
 
Aplicativo de gerenciamento de tarefas com **múltiplas listas**, **categorias personalizadas** e **listas privadas protegidas por biometria**. As tarefas ficam salvas na nuvem (Firebase), então podem ser acessadas de qualquer dispositivo com a mesma conta.

---
 
## Sumário
 
- [Funcionalidades](#funcionalidades)
- [Como executar](#como-executar)
- [Cliente web](#cliente-web)
- [Segurança e privacidade](#segurança-e-privacidade)
 
---
 
## Funcionalidades
 
**Conta**
- Cadastro e login com **nome de usuário e senha**
- Nomes de usuário são únicos, garantidos por transação no Firestore.
- Sessão persistente: ao reabrir o app, o usuário continua logado.
- Exclusão de conta pelas configurações.
 
**Tarefas (CRUD)**
- Criar, visualizar, editar e excluir tarefas.
- Marcar tarefas como concluídas; as concluídas ficam separadas das pendentes.
- Campos: título, descrição, categoria, prazo, urgência e lembrete.
 
**Listas e categorias**
- Várias listas de tarefas por usuário.
- Categorias padrão  personalizadas.
- Filtro de tarefas por categoria.
- Ao excluir uma categoria, as tarefas dela voltam para "Geral".
 
**Lista privada**
- Cada conta já nasce com uma lista **"Privada"**.
- Para abrir a lista privada, o app exige **digital ou reconhecimento facial**, com o **PIN, padrão ou senha do celular** como alternativa.
- A autenticação é pedida novamente ao sair da lista ou trocar para outra lista privada.
 
**Aparência**
- Tema claro, escuro ou seguindo o sistema.
- Sincronização em tempo real entre dispositivos, via listeners do Firestore.
 
---
 
## Como executar
 
```bash
git clone https://github.com/Xynel0/CompTasx.git
cd CompTasx
```
 
1. Abra a pasta no Android Studio e aguarde a sincronização do Gradle.
2. Selecione um dispositivo/emulador e clique em **Run**.
 
Ou, pela linha de comando:
 
```bash
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/
```

O `.apk` também está disponível nas [releases](https://github.com/Xynel0/CompTasx/releases)

## Cliente web
 
A pasta `docs/` contém um cliente web que usa o **mesmo backend Firebase** 
 
Para rodar localmente:
 
```bash
cd docs
python -m http.server 8000
# abra http://localhost:8000
```
 
No cliente web, a lista privada pede a **senha da conta** como confirmação, já que navegadores não oferecem o mesmo `BiometricPrompt` do Android.

Também é possível acessar a versão web diretamente pelo link clicando [aqui](https://xynel0.github.io/CompTasx/)
 
---
 
## Segurança e privacidade
 
- A autenticação é feita pelo Firebase Authentication; as senhas **não** são armazenadas pelo app.
- A biometria controla o **acesso à lista no aparelho**. Ela não substitui as regras do servidor: quem garante que cada usuário só lê os próprios dados são as **Firestore Security Rules**, que devem permitir acesso a `users/{uid}/**` somente quando `request.auth.uid == uid`.
 
