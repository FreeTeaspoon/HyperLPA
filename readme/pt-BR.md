<p align="center">
  <img src="../app/src/main/res/drawable-nodpi/about_logo.png" alt="Ícone do HyperLPA" width="160">
</p>

<h1 align="center">HyperLPA</h1>

<p align="center">
  <a href="../README.md">English</a> ·
  <a href="zh-Hans.md">简体中文</a> ·
  <a href="zh-Hant.md">繁體中文</a> ·
  <a href="ja.md">日本語</a> ·
  <a href="ko.md">한국어</a> ·
  <a href="de.md">Deutsch</a> ·
  <a href="es.md">Español</a> ·
  <a href="fr.md">Français</a> ·
  <strong>Português (Brasil)</strong>
</p>

<p align="center">
  Um Assistente Local de Perfis (LPA) nativo para Android para gerenciar perfis eSIM com leitores eUICC compatíveis.
</p>

<p align="center">
  <a href="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml"><img src="https://github.com/FreeTeaspoon/HyperLPA/actions/workflows/android.yml/badge.svg?branch=main" alt="Verificações Android"></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-blue.svg" alt="Licença GPL-3.0"></a>
  <a href="https://github.com/FreeTeaspoon/HyperLPA/releases"><img src="https://img.shields.io/github/v/release/FreeTeaspoon/HyperLPA?display_name=tag&sort=semver" alt="Versão no GitHub"></a>
</p>

Gerencie perfis eSIM, baixe novos planos e alterne entre eles em uma interface Miuix.
Conecte-se usando um smartphone compatível, um leitor USB ou Bluetooth, ou um dispositivo Android pareado.

---

## Capturas de tela

<div align="center">

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Perfis</th>
      <th width="33%" align="center">Detalhes</th>
      <th width="33%" align="center">Baixar perfil</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/pt-BR/profiles.webp"><img src="../screenshots/pt-BR/profiles.webp" alt="Perfis"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/profile-details.webp"><img src="../screenshots/pt-BR/profile-details.webp" alt="Detalhes do perfil"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/download.webp"><img src="../screenshots/pt-BR/download.webp" alt="Confirmação de download"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Aparência e exibição</th>
      <th width="33%" align="center">Configurações</th>
      <th width="33%" align="center">Modo escuro</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/pt-BR/appearance.webp"><img src="../screenshots/pt-BR/appearance.webp" alt="Editor de aparência"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/settings.webp"><img src="../screenshots/pt-BR/settings.webp" alt="Configurações"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/profiles-dark.webp"><img src="../screenshots/pt-BR/profiles-dark.webp" alt="Perfis no modo escuro"></a></td>
    </tr>
  </tbody>
</table>

<table>
  <thead>
    <tr>
      <th width="33%" align="center">Notificações</th>
      <th width="33%" align="center">Ferramentas</th>
      <th width="33%" align="center">Primeiros passos</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center"><a href="../screenshots/pt-BR/notifications.webp"><img src="../screenshots/pt-BR/notifications.webp" alt="Notificações"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/tools.webp"><img src="../screenshots/pt-BR/tools.webp" alt="Ferramentas"></a></td>
      <td align="center"><a href="../screenshots/pt-BR/onboarding.webp"><img src="../screenshots/pt-BR/onboarding.webp" alt="Configuração inicial"></a></td>
    </tr>
  </tbody>
</table>

</div>

As capturas mostram o HyperLPA v0.1.8 com Miuix OS4 Glass e a barra inferior flutuante. Perfis, identificadores e mensagens são fictícios; os nomes de operadoras são ilustrativos e não indicam vínculo.

---

## Primeiros passos

Requer Android 13 ou superior, um eUICC compatível e um leitor suportado.

1. Baixe **`app-arm64-v8a-release.apk`** em [GitHub Releases](https://github.com/FreeTeaspoon/HyperLPA/releases) para a maioria dos celulares e tablets modernos.
2. Abra **Configurações → Leitores eUICC**, ative o tipo de leitor desejado e procure leitores.
3. Selecione o leitor e baixe um perfil usando o código de ativação ou QR Code da sua operadora.

> [!IMPORTANT]
> Ter um celular com eSIM não garante acesso por aplicativos de terceiros. Hardware, firmware, privilégios do Android e a lista de assinaturas APK aceitas pelo cartão definem quais leitores funcionam.
> O APK padrão usa a chave pública [9eSIM Community Key](https://github.com/9esim/9eSIMCommunityKey).

Os backends suportados incluem Android OMAPI, NBridge / OTBridge, USB CCID, Bluetooth LE e RemoCard v2. A telefonia privilegiada está disponível em compilações a partir do código-fonte para integrações de sistema com as permissões necessárias. Para leitores Bluetooth, pareie primeiro nas configurações do Android e conceda permissão de Dispositivos por perto.

Outros APKs dão suporte a aparelhos ARM mais antigos e emuladores x86. Escolha a ABI compatível com o seu aparelho e confira o download com o arquivo `SHA256SUMS` da versão.

No HyperLPA, abra **Configurações → Idioma** para escolher um idioma ou seguir o idioma do Android. No painel web, use o menu **Idioma** ou siga o idioma do navegador.
Ambos oferecem suporte a inglês, espanhol, chinês simplificado, chinês tradicional, francês, alemão, japonês, coreano e português do Brasil. Textos sem tradução aparecem em inglês.

## Recursos

- Ative, desative, renomeie, exclua e organize perfis com etiquetas, lembretes e ícones de operadoras.
- Baixe a partir de códigos de ativação, QR Codes ou links `lpa:`, com fila em lote e progresso em primeiro plano.
- Inspecione armazenamento do eUICC, compatibilidade e detalhes do perfil, processe notificações pendentes e consulte o histórico de operações.
- Gerencie leitores em dispositivos Android pareados e visualize notificações compartilhadas por meio de um relay criptografado.
- Personalize temas claro, escuro ou do sistema, paletas Monet, efeitos e layout dos cartões no editor de aparência ao vivo.
- Faça backup criptografado com senha de configurações e metadados, pesquise opções diretamente nas configurações e exporte relatórios de suporte ocultando dados sensíveis. Os perfis eSIM instalados permanecem no cartão.

## Acesso remoto

Pareie dispositivos Android pelo [relay criptografado](../relay/README.md) para gerenciar seus leitores e visualizar notificações compartilhadas. Um [painel web](../web/README.md) também está disponível. O compartilhamento de notificações exige acesso às notificações do Android e permissão explícita para cada dispositivo autorizado.

## Privacidade

O HyperLPA armazena configurações e metadados dos perfis localmente. Ícones de operadoras e estimativas de tamanho opcionais usam serviços de terceiros; solicitações de ícones podem expor seu endereço IP e sua operadora. O HyperLPA não envia relatórios de instalação.

## Compilar a partir do código-fonte

Requer Java 21, Android SDK 37 e NDK `29.0.14206865`.

```shell
git clone --recurse-submodules https://github.com/FreeTeaspoon/HyperLPA.git
cd HyperLPA
./gradlew :app:assembleDebug
```

Os APKs de depuração são gravados em `app/build/outputs/apk/debug/`.

## Créditos

[OpenEUICC](https://github.com/estkme-group/openeuicc) e [lpac](https://github.com/estkme-group/lpac) fornecem o motor LPA.
O suporte a leitores, busca de ícones de operadoras e previsão de tamanho de perfis (incluindo o banco de referência opcional) tiveram referência no [NekokoLPA2](https://github.com/iebb/NekokoLPA2). Os ícones de operadoras vêm de [operator-icons](https://operator-icons.pages.dev/).
A interface usa [Miuix](https://github.com/compose-miuix-ui/miuix), com referências da tela Sobre e da interface vindas do [Mishka](https://github.com/YuKongA/Mishka).
Os controles e visuais do assistente inicial usam [Nexio Schedule](https://github.com/HaoZai000/NexioSchedule), [NexioUI](https://github.com/HaoZai000/NexioUI) e [SoftGlass](https://github.com/HaoZai000/SoftGlass).

## Contribuir

Relate bugs ou sugira melhorias no [rastreador de issues](https://github.com/FreeTeaspoon/HyperLPA/issues). Inclua o backend de leitor, versão do Android, modelo do dispositivo e um relatório de suporte anonimizado quando útil. Nunca publique códigos de ativação, identificadores eUICC ou credenciais.

Ao preparar uma versão, adicione um arquivo Markdown com o nome da tag em [`.github/release-notes/`](../.github/release-notes/). O GitHub publica esse arquivo como notas da versão.

O HyperLPA usa Kotlin, Jetpack Compose, Miuix e `lpac-jni`, sob a licença [GPL-3.0](../LICENSE). Veja [NOTICE](../NOTICE) para atribuições de terceiros.
