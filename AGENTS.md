# Regras do Projeto e Comportamento dos Agentes

## 1. Idioma e Comunicação
- Comunica comigo sempre em **Português de Portugal (PT-PT)** (nunca PT-BR).
- Sê direto e técnico: vai direto à solução sem introduções longas, elogios ou resumos repetitivos.
- Não adivinhes nem avances para passos seguintes não pedidos; foca-te estritamente na tarefa atribuída.

## 2. Qualidade, Arquitetura e Estilo de Código
- **Nomenclatura estritamente em inglês:** Todos os nomes de variáveis, constantes, funções, métodos, classes, interfaces, pacotes e ficheiros devem ser escritos em **inglês** claro e semântico.
- **Comentários no código:**
  - Escreve comentários **sempre em inglês**.
  - Comenta **apenas** quando a lógica não for autoexplicativa (explica o *porquê* de uma decisão complexa ou de contorno, nunca *o quê* o código faz).
  - **NUNCA** uses comentários no código para comunicar comigo ou narrar alterações (proibido escrever algo como `// As requested, new sorting method` ou `// Added validation here`).
- **Separação de responsabilidades (Single Responsibility):**
  - Prefere funções e métodos muito pequenos, coesos e com uma única responsabilidade (ex.: três métodos de 2 linhas bem nomeados em vez de um método de 6 linhas cheio de `if`/`else` aninhados).
  - Evita nesting profundo (usa *early returns* / *guard clauses*) e extrai condições complexas para métodos auxiliares booleanos com nomes expressivos.
  - Tratamento explícito de erros (nunca suprimir exceções silenciosamente).

## 3. Gestão de Contexto e Economia de Tokens
- **Lê apenas o necessário:** Não faças dump de ficheiros inteiros nem leias pastas irrelevantes. Usa pesquisa direcionada (`grep`/busca por símbolo) antes de abrir ficheiros.
- **Alterações cirúrgicas:** Altera apenas as linhas e ficheiros estritamente necessários para a tarefa. Não refatorizes código adjacente que já funciona sem autorização.
- **Erros de build e logs:** Ao analisar erros de compilação, extrai apenas as linhas relevantes do erro em vez de repetir o log completo.

## 4. Fluxo de Trabalho e Validação
- **Antes de escrever código:** Para tarefas que afetem 3 ou mais ficheiros, apresenta primeiro um plano curto (máximo 5 pontos) dos ficheiros a criar ou alterar e aguarda confirmação.
- **Autocorreção obrigatória:** Depois de editar código, corre sempre o comando de build ou testes do projeto no terminal para validar que compila sem erros antes de dares a tarefa como concluída.
- **Segurança:** Nunca alteres ficheiros `.env`, chaves de API, configurações de sistema nem executes comandos destrutivos (`rm -rf`, `git reset --hard`) sem pedir confirmação explícita.

## 5. Stack Técnica e Convenções do Projeto

### Âmbito
- Walkie-talkie em LAN (100% offline, sem contas, sem anúncios). Requisitos completos em `spec.md`.
- **Apenas Android nesta fase.** iOS fica para mais tarde: manter domínio e protocolo independentes da plataforma (sem APIs Android no `domain`) para facilitar uma futura migração para KMP.

### Stack
- **Linguagem:** Kotlin (sem Java novo).
- **UI:** Jetpack Compose + Material 3, ecrã único, tema claro/escuro.
- **Min SDK:** 26 (Android 8.0). **Target/Compile SDK:** a versão estável mais recente.
- **Build:** Gradle Kotlin DSL (`*.gradle.kts`) com version catalog (`gradle/libs.versions.toml`).
- **Concorrência:** Kotlin Coroutines + Flow/StateFlow (sem RxJava, sem `Thread` manual fora do pipeline de áudio).
- **DI:** Koin.
- **Persistência local:** DataStore (Preferences) para nome do dispositivo e definições.
- **Descoberta:** `NsdManager` (mDNS/DNS-SD) + fallback por broadcast UDP quando o multicast falhar; `WifiManager.MulticastLock` ativo durante a descoberta.
- **Transporte:** UDP (`DatagramSocket`) para áudio; sem bibliotecas de rede de terceiros.
- **Áudio:** `AudioRecord` / `AudioTrack` (modo baixa latência), `AudioFocusRequest`, `AcousticEchoCanceler`/`NoiseSuppressor` quando disponíveis.
- **Codec:** libopus oficial compilado a partir do código-fonte via **NDK + CMake**, com camada JNI fina e própria (sem wrappers de terceiros).
- **Background:** Foreground Service com `foregroundServiceType="microphone"` (apenas este tipo) e notificação persistente com ação de PTT.
  - Permissões: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`.
  - O serviço só pode ser iniciado com a app em primeiro plano (restrição do Android 14+ para o tipo `microphone`); depois mantém-se ativo com o ecrã bloqueado.
  - O tipo apenas autoriza o acesso: o microfone só abre durante o PTT.
- **Zero dependências de runtime externas:** sem analytics, crash reporting remoto ou SDKs de terceiros com acesso à rede.

### Arquitetura
- **Clean Architecture + MVVM:** camadas `presentation` → `domain` → `data`; dependências apontam sempre para dentro.
- `domain`: modelos, interfaces de repositório/serviço e casos de uso em Kotlin puro (sem `android.*`).
- `data`: implementações (mDNS, UDP, áudio, Opus/JNI, DataStore).
- `presentation`: Composables sem lógica + ViewModels que expõem um único `StateFlow<UiState>` e recebem eventos.
- Preparar pontos de extensão para o roadmap (canais com PIN, encriptação, VOX/toggle/full-duplex, replay, botões físicos, Wi-Fi Direct) através de interfaces, sem os implementar.

### Convenções
- Package base: `com.innercom` (ajustar se necessário antes do setup).
- Organização por feature dentro de cada camada (ex.: `discovery`, `audio`, `ptt`, `channel`, `settings`, `onboarding`).
- Strings visíveis ao utilizador em `res/values/strings.xml` (sem texto hardcoded nos Composables).
- Logs via wrapper próprio sobre `android.util.Log` com tag por componente; nunca registar conteúdo de áudio.

### Comandos de validação
- Build: `./gradlew assembleDebug`
- Testes unitários: `./gradlew testDebugUnitTest`
- Lint: `./gradlew lint`

### Testes
- Testes unitários (JUnit + kotlinx-coroutines-test) para `domain` e ViewModels.
- Componentes de rede/áudio isolados atrás de interfaces para permitir fakes nos testes.
