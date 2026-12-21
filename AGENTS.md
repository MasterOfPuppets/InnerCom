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
- **Apenas Android nesta fase**, mas sem comprometer outras plataformas no futuro (PC, browser/iOS via ponte, iOS nativo, Android TV).

### Princípios multiplataforma
- O **protocolo de rede** é o contrato entre plataformas: documentado em `docs/protocol.md`, binário, versionado, sem nada específico de Android/Kotlin. Qualquer alteração ao formato exige atualizar o documento; até a app ser publicada não há compatibilidade entre versões a manter, por isso a versão só sobe depois do lançamento.
- Áudio fixo: **Opus 48 kHz mono, frames de 20 ms**.
- Identidade por **UUID estável** por dispositivo, nunca por IP.
- Cada par anuncia **capacidades** (transmitir, ouvir, versão do protocolo); dispositivos "só ouvir" (ex.: TV sem microfone) são válidos.
- Cabeçalho com campo de flags reservado para encriptação e canais com PIN.
- Browsers não suportam UDP nem mDNS: integração futura via ponte WebSocket/WebRTC num dispositivo da rede (atrás da interface `PacketTransport`).

### Stack
- **Linguagem:** Kotlin (sem Java novo).
- **UI:** Jetpack Compose + Material 3, ecrã único, tema claro/escuro.
- **Min SDK:** 26 (Android 8.0). **Compile SDK:** 37.1 (exigido pelo Compose atual). **Target SDK:** 37 (Android 17).
- **Rede local (Android 17+):** com target 37, todo o tráfego local (UDP unicast/broadcast/multicast, mDNS) exige a permissão de runtime `ACCESS_LOCAL_NETWORK` (grupo "Dispositivos próximos"). A descoberta só arranca quando concedida (`LocalNetworkAccess` no `:core`).
- **Módulos Gradle:** `:core` (Kotlin/JVM puro, sem dependências Android — convertível em Kotlin Multiplatform) e `:app` (Android).
- **Build:** Gradle Kotlin DSL (`*.gradle.kts`) com version catalog (`gradle/libs.versions.toml`).
- **Concorrência:** Kotlin Coroutines + Flow/StateFlow (sem RxJava, sem `Thread` manual fora do pipeline de áudio).
- **DI:** Koin.
- **Persistência local:** DataStore (Preferences) para nome do dispositivo e definições.
- **Descoberta:** `NsdManager` (mDNS/DNS-SD) + fallback por broadcast UDP quando o multicast falhar; `WifiManager.MulticastLock` ativo durante a descoberta.
- **Transporte:** UDP (`DatagramSocket`) para áudio; sem bibliotecas de rede de terceiros.
- **Áudio:** `AudioRecord` / `AudioTrack` (modo baixa latência), `AudioFocusRequest`, `AcousticEchoCanceler`/`NoiseSuppressor` quando disponíveis.
- **Codec:** libopus oficial compilado a partir do código-fonte via **NDK + CMake**, com camada JNI fina e própria (sem wrappers de terceiros).
- **Background:** Foreground Service com `foregroundServiceType="microphone"` (apenas este tipo) e notificação persistente (estado atual, ação "Silence" que corta só a conversa recebida e ação "Open"; sem PTT nem saída na notificação).
  - Permissões: `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (pedido direto de exceção à otimização de bateria, no onboarding).
  - O serviço só pode ser iniciado com a app em primeiro plano (restrição do Android 14+ para o tipo `microphone`); depois mantém-se ativo com o ecrã bloqueado.
  - O tipo apenas autoriza o acesso: o microfone só abre durante o PTT.
  - O switch on/off no topo da app para o serviço e tira o dispositivo da rede (anuncia GOODBYE); não é persistido, a app abre sempre ligada.
- **Zero dependências de runtime externas:** sem analytics, crash reporting remoto ou SDKs de terceiros com acesso à rede.

### Arquitetura
- **Clean Architecture + MVVM:** camadas `presentation` → `domain` → `data`; dependências apontam sempre para dentro.
- `:core` → `com.innercom.core.domain` (modelos, interfaces, casos de uso), `com.innercom.core.protocol` (formato dos pacotes) e `com.innercom.core.logging`.
- `:app` → `com.innercom.data` (mDNS, UDP, áudio, Opus/JNI, DataStore), `com.innercom.service` (Foreground Service), `com.innercom.presentation` (Compose + ViewModels), `com.innercom.di` (módulos Koin).
- `presentation`: Composables sem lógica + ViewModels que expõem um único `StateFlow<UiState>` e recebem eventos.
- Preparar pontos de extensão para o roadmap (canais com PIN, encriptação, VOX/toggle/full-duplex, replay, botões físicos, Wi-Fi Direct) através de interfaces, sem os implementar.

### Convenções
- Package base: `com.innercom`.
- Organização por feature dentro de cada camada (ex.: `discovery`, `audio`, `session`, `feedback`, `identity`, `settings`, `onboarding`, `talk`).
- **Todas** as strings visíveis ao utilizador (UI, notificações, mensagens de erro, onboarding) vivem em `res/values/strings.xml` e são localizáveis; nunca texto hardcoded no código.
- Exceção: o nome da app (`app_name` = "InnerCom") é marca e fica `translatable="false"`.
- Idioma inicial: **apenas inglês**. Outras línguas entram mais tarde como `res/values-<locale>/strings.xml`, sem alterar código.
- Mensagens produzidas no `:core` são expostas como identificadores/tipos (ex.: enum de erro), nunca como texto; a tradução acontece na camada de apresentação.
- Logs via interface `Logger` do `:core`, implementada no Android sobre `android.util.Log`; nunca registar conteúdo de áudio.

### Comandos de validação
- Build: `./gradlew assembleDebug`
- Testes unitários: `./gradlew :core:test testDebugUnitTest`
- Lint: `./gradlew lint`
- Testes instrumentados (precisam de dispositivo; não usar `connectedAndroidTest`, que desinstala a app e apaga a identidade guardada):
  `./gradlew installDebug installDebugAndroidTest` seguido de
  `adb shell am instrument -w com.innercom.test/androidx.test.runner.AndroidJUnitRunner`

### Código nativo
- libopus é um submódulo git em `third_party/opus`, fixo numa tag de release (atualmente `v1.6.1`). Clonar com `git clone --recurse-submodules` ou correr `git submodule update --init`.
- NDK e CMake fixos em `app/build.gradle.kts` (`ndkVersion`, `externalNativeBuild.cmake.version`); o Gradle instala-os automaticamente no SDK.
- O Opus é sempre compilado com `-O2`, mesmo em debug, para que os testes de latência sejam realistas.

### Testes
- Testes unitários (JUnit + kotlinx-coroutines-test) para `domain` e ViewModels.
- Componentes de rede/áudio isolados atrás de interfaces para permitir fakes nos testes.
