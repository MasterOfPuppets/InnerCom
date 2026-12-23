# Missão: Construir uma app de Walkie-Talkie em Rede Local (MVP)

Atua como um engenheiro de software sénior especialista em aplicações mobile multiplataforma e redes locais de baixa latência. O teu objetivo é arquitetar e desenvolver o MVP de uma aplicação de **walkie-talkie em rede Wi-Fi local (100% offline, zero contas, zero publicidade)**.

## 1. Stack e Princípios Técnicos
- **Objetivo:** Funcionar de forma idêntica e fiável em Android e iOS (Kotlin/Swift nativo, tu escolhes a melhor opção para áudio de baixa latência em segundo plano e mDNS).
- **Zero Cloud / Zero Contas:** Toda a descoberta e comunicação acontecem estritamente na LAN (Wi-Fi local).
- **Baixa Latência:** Transmissão de áudio via UDP com codec **Opus** (alvo: latência < 100 ms na mesma rede).
- **Privacidade:** Sem rastreamento, sem anúncios, sem dependências externas em tempo de execução.

## 2. Escopo do MVP (Implementar agora)
1. **Descoberta automática na rede local:**
   - Usar `mDNS / Zeroconf` para detetar automaticamente outros dispositivos com a app aberta na mesma rede.
   - Atribuir um nome aleatório editável ao dispositivo (persistido localmente).
   - Fallback básico caso pacotes multicast falhem ou sejam bloqueados pelo router.
2. **Canais e Comunicação:**
   - Canal **"Geral"** (broadcast/multicast local ou unicast para todos os pares descobertos).
   - Comunicação **1-para-1** ao selecionar um dispositivo específico na lista.
3. **Botão Push-to-Talk (PTT):**
   - Botão central grande e responsivo: premir e segurar para transmitir, largar para ouvir.
   - O microfone deve permanecer **totalmente desligado** quando não se está a transmitir (poupança de bateria).
   - Ao transmitir em PTT, silenciar/mutar o altifalante local para evitar microfonia (*feedback*).
4. **Feedback Visual e Sonoro:**
   - Som subtil de início e fim de transmissão (*roger beep*).
   - Indicação visual clara no ecrã de quem está a transmitir em tempo real.
5. **Segundo Plano (Background):**
   - **Android:** Implementar *Foreground Service* com notificação persistente para escuta com o ecrã bloqueado.
   - **iOS:** Configurar corretamente `AVAudioSession` e *background modes* de áudio para evitar suspensão imediata.
6. **UI/UX:**
   - Ecrã único, limpo e moderno (suporte a tema escuro e claro).
   - Alternador rápido entre **altifalante** e **auricular**.
   - Fluxo de *onboarding* simples que explica claramente cada permissão antes de a pedir (microfone, rede local no iOS, notificações, otimização de bateria no Android).

### Decisões tomadas no MVP (Android)
- **Plataformas:** só Android nesta fase; iOS e outras plataformas ficam para depois, sem decisões que as bloqueiem.
- **Destino da conversa:** com um só par, é o destino implícito; com vários, toca-se num para o escolher (novo toque limpa); quem nos fala diretamente passa a ser o selecionado. "Para todos" nunca é a opção por omissão: prime-se o PTT e desliza-se para cima.
- **Half-duplex:** enquanto alguém fala, o PTT fica bloqueado.
- **Silêncio (mute) global:** cala toda a app e é anunciado aos outros, que deixam de enviar áudio e mostram "Muted". Durante chamadas telefónicas/VoIP o dispositivo comporta-se como em silêncio.
- **Nome do dispositivo:** nomes aleatórios divertidos (estilo Docker), editáveis; opção para gerar um novo em cada arranque. A identidade interna (UUID) mantém-se.
- **Notificação:** mostra o estado; ações "Silence" (corta só a conversa em curso) e "Open". O PTT faz-se na app.
- **Ligar/desligar:** switch on/off na app; ao desligar, os outros são avisados de imediato.
- **Definições:** volume e estilo dos bips (com pré-visualização), vibração e nome aleatório por arranque. Os valores de rede (porta UDP, heartbeat, etc.) são persistidos e ajustáveis, mas ainda sem ecrã.
- **Cópias de segurança:** desativadas, para que a identidade nunca seja duplicada noutro telemóvel.

## 3. Caveats e Armadilhas Obrigatórias a Tratar
- **Gestão de Foco de Áudio:** Lidar corretamente com `AudioFocus` (Android) e `AVAudioSession` (iOS) para pausar/atenuar música e ceder prioridade a chamadas telefónicas normais.
- **AP Isolation / Falhas de Rede:** Detetar quando não é possível comunicar entre pares e apresentar uma mensagem de erro clara ao utilizador (em vez de falhar silenciosamente).
- **Otimização de Bateria (Android):** Incluir uma verificação/aviso amigável para guiar o utilizador a desativar a otimização agressiva de bateria (especialmente útil em Xiaomi/Samsung/Huawei).
- **Prevenção de Eco:** Garantir que não ocorre *feedback* acústico quando dois dispositivos estão próximos.
- **Permissões Dinâmicas:** Tratar corretamente permissões de Android 13/14+ (notificações, microfone, rede) e iOS (Local Network permission + Privacy strings no `Info.plist`).

## 4. Roadmap Futuro (NÃO implementar agora, apenas preparar a arquitetura)
Mantém o código modular para facilitar estas adições futuras:
- Canais nomeados e privados com PIN.
- Encriptação ponta-a-ponta (DTLS/TLS) na LAN.
- Modo *Toggle* (travar PTT), VOX (ativação por voz) e *Full-Duplex*.
- Replay da última mensagem recebida (cache local).
- Mapeamento de botões físicos (volume / auriculares Bluetooth).
- Ligação sem router (Wi-Fi Direct / Hotspot).
- **Modo gerido (gestor desktop) — direção estratégica:** transformar o InnerCom numa central de comunicação interna para empresas, sobre os dispositivos que os funcionários já têm (próprios ou fornecidos pela empresa), sem hardware dedicado.
  - **Dois modos:** sem gestor, o sistema funciona em modo ad hoc, como hoje (caso doméstico, zero configuração). Com um gestor na rede, ganha gestão. O modo ad hoc nunca deixa de funcionar sozinho.
  - **Registo único por QR:** o funcionário lê uma vez o QR do gestor; o gestor fica a saber para sempre que dispositivo é de que pessoa.
  - **Gestão:** diretório de pessoas e nomes ("extensões"), grupos de difusão (ex.: cozinha, armazém, receção), adicionar e remover pessoas de grupos, bloquear o acesso (ex.: quando um funcionário sai), vista de conjunto de quem está ligado. Aloja também a ponte para browser e os certificados.
  - **Segurança obrigatória:** os dispositivos só aceitam ordens assinadas pelo gestor em que se registaram, e o áudio entre dispositivos registados é encriptado com chaves distribuídas pelo gestor. Bloquear alguém implica rodar as chaves, para que o dispositivo bloqueado deixe de ouvir e falar mesmo continuando na mesma rede. Usa os campos de flags reservados no cabeçalho do protocolo.
  - **Retransmissor:** em redes de empresa com isolamento entre clientes, multicast bloqueado ou várias sub-redes, os dispositivos falam através do gestor.
  - **Posicionamento:** os sistemas com hardware próprio (Motorola, Nokia, Zebra, Vocera, Theatro) não são concorrência direta; o alvo são pequenos e médios negócios que querem usar os telemóveis que já existem.
- **Clientes noutras plataformas** (por ordem de prioridade):
  1. **Ponte para browser:** um dispositivo da rede (telemóvel Android ou PC) serve uma página web e faz a ponte WebSocket/WebRTC ↔ protocolo UDP, para que iPhones e outros dispositivos sem app se juntem ao InnerCom pelo browser, sem instalar nada.
     - A validar: o browser só dá acesso ao microfone em contexto seguro (HTTPS), o que numa LAN obriga a um certificado aceite pelo dispositivo; e o Safari suspende a página com o ecrã bloqueado, por isso só funciona com a página aberta.
     - Endereço: qualquer Android com o InnerCom pode ser ponte e mostra um código QR com o endereço atual (ex.: `https://192.168.1.80:47821`), lido pela câmara do iPhone. Um nome fixo `innercom.local` (Bonjour) fica por testar no Android; um IP reservado no router é opcional.
     - Primeiro passo: protótipo para confirmar se o Safari dá acesso ao microfone com um certificado gerado pela ponte (aceitando o aviso) ou se é preciso instalar um perfil com o certificado no iPhone.
  2. **Versão desktop (PC):** cliente nativo que fala o protocolo diretamente; pode também alojar a ponte para browser.
  3. **Android TV:** cliente "só ouvir" (sem microfone), já previsto nas capacidades do protocolo.
  4. **iOS nativo:** improvável; só se a app tiver muita procura. Exige Mac, Swift e conta paga de programador Apple, e o iOS restringe rede local e segundo plano.
- Secção "Avançado" nas definições para os valores de rede (porta UDP, heartbeat, timeouts).
- **Alerta silencioso em *mute*:** quando alguém fala para um dispositivo em *mute*, mostrar um sinal visual sem som (ex.: ecrã a piscar) para o utilizador saber que o estão a chamar.
  - Hoje quem envia não manda nada a pares em *mute*; exigirá enviar-lhes pelo menos o `TALK_START` (ou um pacote próprio de chamada) e documentá-lo em `docs/protocol.md`.
  - **Transcrição (speech-to-text):** o alerta mostra também o texto do que foi dito. Particularmente útil em Android TV.
    - Tem de funcionar offline (reconhecimento no dispositivo, sem serviços na cloud).
    - Decidido: a transcrição é feita em quem fala e enviada como texto num pacote novo (ex.: `TRANSCRIPT`, com o ID da conversa e o texto UTF-8, repetido como os pacotes de controlo), documentado em `docs/protocol.md`. Assim funciona em recetores sem reconhecimento de voz, como muitas TVs, e não é preciso enviar áudio a quem está em *mute*.
- **"Chamar" um dispositivo com a app fechada (apenas se for viável):** notificação push que acorda a app no destinatário.
  - Com a app terminada, nada escuta na LAN, logo não há solução 100% local; exigiria push via internet (ex.: FCM com mensagens de alta prioridade) e um servidor de relay.
  - Por colidir com os princípios *Zero Cloud / Zero Contas*, só avançar como funcionalidade **opcional e desligada por omissão**, sem contas nem dados pessoais (apenas tokens anónimos).
  - Antes de implementar: validar viabilidade (custo/manutenção do relay, dependência dos Google Play Services, restrições de arranque do Foreground Service `microphone` a partir de push no Android 14+).

## 5. Como Executar (Passo a Passo)
Antes de escreveres código:
1. Apresenta a **arquitetura proposta** (stack escolhida, bibliotecas de áudio/Opus/mDNS, estrutura de pastas e estratégia para background no Android/iOS).
2. Aguarda a minha aprovação ou avança apenas após validar eventuais dependências nativas críticas.
3. Depois de aprovado, implementa o projeto de forma incremental (Setup → Rede/mDNS → Áudio UDP/Opus → PTT & UI → Background & Permissões → Testes/Logs).
4. Em cada etapa, explica brevemente o que fizeste e como posso testar em dois dispositivos reais na mesma rede Wi-Fi.