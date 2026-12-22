# VULCÃO PROTEGE+

Aplicativo Android **gratuito e de código aberto** para ajudar a proteger
pessoas idosas — e qualquer pessoa — contra:

- anúncios e rastreadores em aplicativos e navegadores;
- notificações falsas e golpes (por exemplo, notificações do Chrome dizendo
  que o celular está com vírus, prêmios falsos e pedidos urgentes de Pix);
- aplicativos recém-instalados, vindos da Play Store ou de fora dela
  (sideload), que exibem anúncios demais ou pedem permissões perigosas.

A interface é propositalmente simples: **fonte grande, poucos botões,
linguagem direta em português**. Foi pensado para famílias que queiram ajudar pessoas com menos
intimidade com celular.

> **Honestidade primeiro:** nenhum aplicativo sem root bloqueia 100% dos
> anúncios no Android. Este projeto tenta ao máximo dentro das regras do
> sistema, sem prometer milagre. Veja [Limites](#limites-honestos-sem-root).

## O que ele faz

### 1. Filtro de anúncios por DNS local (VPN local)

O Android só permite filtrar o tráfego de outros aplicativos por meio de uma
VPN. O VULCÃO PROTEGE+ cria uma **VPN local, dentro do próprio celular**:

- nenhum dado é enviado para servidor nosso (não existe servidor nosso);
- as consultas DNS (a "agenda de endereços" da internet) são comparadas com
  listas de domínios conhecidos de anúncios e rastreadores
  (`app/src/main/assets/blocklist/`);
- domínio da lista ativa → resposta bloqueada (NXDOMAIN);
- domínio normal → consulta encaminhada para um resolvedor público
  (por padrão, 1.1.1.1 da Cloudflare; configurável no código);
- funciona para navegadores e para muitos aplicativos que carregam anúncios
  de domínios separados do conteúdo e usam o DNS do sistema;
- em **Ajustes do filtro**, você pode desligar só a lista de rastreadores ou
  escolher retomar após reiniciar se o filtro estava ligado;
- o painel conta consultas bloqueadas, respondidas e com falha por sessão.
  Isso não conta anúncios removidos nem guarda os domínios consultados.

### 2. Monitor de instalação de aplicativos

Quando o Android comunica uma instalação e permite ver os dados do app,
o monitor tenta:

- identifica a origem da instalação (Play Store, outro app, instalador do
  sistema etc.);
- conta permissões perigosas pedidas (SMS, acessibilidade, sobrepor outros
  apps, ler notificações, instalar outros apps…);
- calcula uma **pontuação de risco** e avisa com uma notificação clara,
  em fonte grande, se algo parecer suspeito.

### 3. Monitor de notificações suspeitas (anti-golpe)

Com a permissão de **acesso a notificações** (o usuário ativa manualmente
nas configurações), o app lê título e texto das notificações e aplica
regras em português para detectar padrões clássicos de golpe:

- "seu celular está infectado / com vírus, clique aqui";
- "você ganhou um prêmio / iPhone / vale-presente";
- urgência com Pix, boleto vencido, conta bloqueada, código de verificação;
- remetentes que imitam banco, Correios, Receita, INSS, operadora;
- links encurtados ou domínios estranhos pedindo senha/dados.

Quando detecta risco alto, mostra um alerta próprio: **"Cuidado: isto pode
ser golpe. Não clique. Pergunte a um familiar."** — sem apagar a notificação
original (o Android e o bom senso mandam não esconder evidência).

### 4. Pontuação de risco adaptativa

Quando há sinais disponíveis, o monitor pode calcular uma nota de risco de 0 a 100:
anúncios/notificações em excesso, notificações suspeitas, permissões
perigosas e origem da instalação. O usuário (ou um familiar) pode responder
**"Este app é confiável"** ou **"Este app é suspeito"**, e os pesos da
pontuação se ajustam aos poucos, no próprio aparelho. Detalhes em
[`docs/arquitetura.md`](docs/arquitetura.md) e em
`app/src/main/java/org/vulcao/protege/risk/RiskScorer.kt`.

## Limites honestos (sem root)

- **Não bloqueia tudo.** Anúncios servidos do mesmo domínio do conteúdo
  (ex.: vídeos do YouTube, anúncios dentro de redes sociais) não podem ser
  separados por DNS.
- **DNS criptografado escapa.** Apps/navegadores usando DNS-over-HTTPS
  (DoH) próprio podem ignorar o filtro. Não desligue o DNS seguro apenas para
  ampliar a filtragem. Tráfego IPv6 não passa pelo filtro e DNS por TCP ainda
  não é tratado.
- **Uma VPN por vez.** O Android permite só uma VPN ativa. Se a pessoa usa
  outra VPN (trabalho, banco), terá de escolher.
- **Bateria e rede:** a VPN local usa recursos do aparelho. A internet pode
  falhar mesmo com o túnel ligado se a rede não alcançar o resolvedor DNS.
  Confira o contador de falhas ou desligue o filtro para comparar.
- **Notificações:** sem a permissão de acesso a notificações, o monitor
  anti-golpe não funciona. Essa permissão é sensível: só ative em apps em
  que você confia — por isso o código é aberto e auditável.
- **Instalação:** o Android limita os avisos de instalação e o acesso a
  dados de outros apps. O monitor não cobre todas as instalações, não as
  impede e não substitui o Google Play Protect.
- **Não é antivírus.** Não analisa arquivos nem remove malware. É uma camada
  de proteção e alerta, não uma garantia.
- Alguns aplicativos de banco podem estranhar qualquer VPN ativa. Se um app
  essencial quebrar, desative a proteção e avise no projeto (issue).

## Privacidade

- **A análise roda no aparelho.** Sem conta, servidor do app, analytics ou
  rastreadores — seria ironia demais ter rastreador num bloqueador.
- As consultas DNS permitidas saem do aparelho por UDP, sem criptografia,
  para o resolvedor público configurado
  (1.1.1.1), como já iriam ao resolvedor da operadora/Wi-Fi. Quem quiser
  pode trocar o resolvedor no código.
- Textos de notificações são analisados na memória e **não são enviados**
  para lugar nenhum. Apenas contadores e pontuações por aplicativo ficam
  guardados localmente (SharedPreferences).
- Permissões pedidas e por quê:
  - `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: manter a VPN
    local ativa com notificação visível;
  - `POST_NOTIFICATIONS`: mostrar alertas de golpe/instalação; Android 13+
    pede essa permissão separadamente do acesso para ler notificações;
  - `RECEIVE_BOOT_COMPLETED`: (opcional) retomar a proteção ao reiniciar;
  - acesso a notificações (configuração manual): monitor anti-golpe;
  - consentimento de VPN (tela do sistema): filtro DNS local.
  - **Não** pedimos acessibilidade, leitura de SMS, contatos, localização
    nem `QUERY_ALL_PACKAGES`.

## Instalação

### Para usar (família)

1. [Baixe o APK mais recente](https://github.com/guardioesdaterra/vulcao-protege-plus/releases/latest/download/vulcao-protege-plus-universal-debug.apk) e abra o arquivo no Android. Não precisa de login ou de extrair ZIP.
2. Abra o app e toque em **"Ligar filtro"**; aceite a
   tela de consentimento de VPN do Android.
3. Toque em **"Configurar alertas"** e permita o acesso a
   notificações do VULCÃO PROTEGE+ nas configurações.
4. Pronto. Deixe o ícone na tela inicial e combine com a pessoa: **alerta
   vermelho = não clicar, chamar um familiar.**

> Instalar APK de fora da Play Store é justamente um vetor de golpe.
> Só instale builds cuja origem você conhece e, se possível, confira o
> código. Para a avó, o ideal é um familiar instalar pessoalmente.

### Para compilar (desenvolvedores)

Pré-requisitos: Android Studio (recomendado) ou JDK 17 + Android SDK 34.

```bash
git clone <este-repositório>
cd vulcao-protege-plus
# Abra no Android Studio e rode no aparelho, ou:
gradle testDebugUnitTest lintDebug assembleDebug   # Gradle 8.7
```

Este repositório traz a estrutura Gradle mínima
(`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`,
`gradle/wrapper/gradle-wrapper.properties`). O binário
`gradle-wrapper.jar` e o script `gradlew` são gerados pelo Android Studio
na primeira abertura (ou com `gradle wrapper` se você tiver o Gradle
instalado) — assim não versionamos binário opaco num projeto de segurança.

Versões: Android Gradle Plugin 8.5.2, Kotlin 1.9.24, `compileSdk 34`,
`minSdk 26` (Android 8+), `targetSdk 34`. O APK só usa o Android e a
biblioteca padrão do Kotlin. JUnit é usado apenas nos testes de código.

## Listas de bloqueio

Em `app/src/main/assets/blocklist/`:

- `ads.txt` — domínios de redes de anúncios;
- `trackers.txt` — rastreadores comuns, com opção de desativar a lista.

Os alertas de golpe usam regras de texto; o DNS não inclui lista de sites de golpe.

São listas iniciais, pequenas e auditáveis de propósito. O projeto pode
importar listas públicas maiores (ex.: StevenBlack/hosts, EasyList) no
futuro, respeitando as licenças de cada uma e medindo impacto em bateria.

## Documentação

- [`docs/pesquisa-dns.md`](docs/pesquisa-dns.md) — comparação de projetos e escolhas do v0.3.0.
- [`docs/teste-interface.md`](docs/teste-interface.md) — roteiro de teste seguro no aparelho.

- [`docs/ameacas.md`](docs/ameacas.md) — golpes comuns contra idosos,
  notificações do Chrome, apps cheios de anúncios, sideload e o que fazer.
- [`docs/arquitetura.md`](docs/arquitetura.md) — como cada peça funciona,
  a pontuação adaptativa e decisões de projeto.
- [`docs/guia-rapido-familia.md`](docs/guia-rapido-familia.md) — proteger o
  celular do familiar hoje (DNS privado, notificações do Chrome, Play
  Protect) e roteiro de teste do app antes de instalar para valer.

## Contribuindo

- Regras anti-golpe novas: adicione em `AntiGolpeRules.kt` com um exemplo
  real (anonimizado) em `docs/ameacas.md`.
- Domínios novos: uma linha por domínio, com fonte na mensagem do commit.
- Falso positivo que quebra banco/governo/saúde é prioridade máxima.
- Textos sempre em pt-BR simples, pensando em quem tem 80 anos e pouca
  visão. Fonte grande não é enfeite: é requisito.

## Publicação (GitHub Pages + GitHub Releases)

O repositório já vem pronto para publicar, sem nenhuma dependência externa:

- **Landing page:** [`site/index.html`](site/index.html) — página estática
  única, estilo vulcao.org (fundo AMOLED preto puro, alto contraste, acento
  laranja), pt-BR, acessível, sem fontes/scripts/CDN externos.
- **[`.github/workflows/pages.yml`](.github/workflows/pages.yml)** — publica
  `site/` no GitHub Pages a cada push na `main` que toque em `site/`
  (ou manualmente em Actions → “GitHub Pages — landing” → Run workflow).
- **[`.github/workflows/android.yml`](.github/workflows/android.yml)** —
  gera e testa o **APK universal** (um arquivo para Android 8+). Quando uma
  nova versão passa nos testes da `main`, publica uma tag `vX.Y.Z` no commit
  testado e uma [release no GitHub](https://github.com/guardioesdaterra/vulcao-protege-plus/releases) com o `.apk` e o `.sha256` separados.
  Builds de QA e PR não publicam. Se a versão já tiver uma release, o CI não
  a sobrescreve.

### Passo a passo (uma vez)

1. Crie e inicialize o repositório no GitHub com a branch `main`.
2. No repositório: **Settings → Pages → Build and deployment → Source:
   “GitHub Actions”**. Sem isso o workflow do Pages falha.
3. Envie o código para `main`. Os dois workflows aparecem na aba **Actions**.
   A URL da landing aparece no job “Publicar” e em Settings → Pages.
4. Para uma nova versão, aumente `versionName` (formato `X.Y.Z`) e
   `versionCode` em `app/build.gradle.kts` e envie as mudanças à `main`.
5. Para baixar o APK, use o botão do site ou a [release mais recente](https://github.com/guardioesdaterra/vulcao-protege-plus/releases/latest).
   O link do botão acompanha a última release sem precisar republicar o site.

### Por que o APK do CI é `assembleDebug`?

O repositório não contém keystore — chave de assinatura nunca vai para o
Git, e um `assembleRelease` sem assinatura não instala. O CI usa
`assembleDebug`: APK assinado com a chave de debug, instalável e testável,
mas **não** é build de loja nem para distribuição ampla. Para publicar de
verdade: crie um keystore próprio, guarde-o fora do repo (ex.: secrets do
GitHub Actions), configure a assinatura do build type `release` e troque o
comando do workflow para `./gradlew assembleRelease`.

O CI usa Gradle 8.7 pelo `setup-gradle`. `gradlew` e `gradle-wrapper.jar`
não estão versionados no repositório.

## Licença

MIT — veja [`LICENSE`](LICENSE). Use, copie, melhore e compartilhe,
mantendo o aviso de copyright. Sem garantia de nenhum tipo: proteção
ajuda, mas conversa e atenção da família continuam sendo a melhor defesa.

---

*VULCÃO PROTEGE+ — parte do ecossistema Guardiões da Terra / Observatório
do Vulcão (Planalto Vulcânico, MG/SP). Rara é a água. Rara é a vida.
E rara também é a tranquilidade de quem a gente ama.*
