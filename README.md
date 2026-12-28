# Bebe Awa / Drink Wawa

Lembrete de água para Android, com um gatinho de canudinho e memes.
Em português, inglês e espanhol, sem anúncios e sem conta.

**[Baixar o APK](https://github.com/MattRahmeier/bebe-awa/releases/latest)** (Android 8 ou mais novo)

<p>
  <img src="screenshots/inicio.jpg" alt="Tela inicial com o copo, a meta e a próxima pausa para água" width="200">
  <img src="screenshots/lembrete.jpg" alt="Lembrete em tela cheia com um meme e botões para registrar" width="200">
  <img src="screenshots/som.jpg" alt="Animação depois de registrar, com um vídeo de música" width="200">
</p>
<img src="screenshots/widget.jpg" alt="Widget com meme, progresso e botões de registro" width="400">

## O que faz

- **Lembretes** entre a hora de acordar e a de dormir, com meme, sino, vibração e botões para registrar sem abrir o app. Com o celular bloqueado, podem aparecer em tela cheia.
- **Alarmes** criados no app Relógio do celular, para quem precisa de algo mais insistente.
- **Widgets** com o progresso, o meme do momento e botões de registro.
- **Meta diária** calculada pelo perfil e ajustada pelo calor da sua cidade.
- **Bebidas diferentes**: café, refrigerante, energético, leite, água com gás e outras contam conforme a hidratação que oferecem. As fontes estão em [sources-pt.md](app/src/main/assets/sources-pt.md).
- **Dicas** em texto e músicas de jogos e da cultura pop.
- **Histórico e estatísticas**, com integração opcional ao Health Connect.

Os valores são aproximados e não substituem orientação médica.

## Instalar

1. Baixe o `BebeAwa.apk` na [página de versões](https://github.com/MattRahmeier/bebe-awa/releases/latest).
2. Abra o arquivo no celular e permita a instalação de fontes desconhecidas, se o Android pedir.
3. Em Ajustes > Notificações, libere a economia de bateria para os lembretes não atrasarem.
4. Use "Testar lembrete agora" para conferir o som e a vibração.

O som segue o volume de notificações do aparelho.

## Internet e privacidade

O app não tem servidor, conta, anúncios nem rastreamento. Registros e perfil ficam no aparelho.
Ele não usa o GPS: a cidade é digitada, e é opcional. A internet serve só para:

- **Clima:** a cidade informada é consultada no [Open-Meteo](https://open-meteo.com/). A previsão de até 16 dias fica guardada para uso sem conexão.
- **Vídeos:** o player do YouTube carrega quando uma dica com música aparece.

Sem internet, registro, lembretes, widgets e dicas em texto continuam funcionando.

## Compilar

Precisa do Android Studio (ou JDK 21) e do Android SDK 37.

```bash
./gradlew :app:testPlayDebugUnitTest      # testes
./gradlew :app:assembleFdroidRelease      # APK em app/build/outputs/apk/fdroid/release/
```

Sem uma chave própria em `signing_keys/`, o APK é assinado com a chave de debug da sua máquina e não atualiza uma instalação feita com o APK daqui.

## Créditos e licença

Versão modificada do [HydroTracker](https://github.com/Econ01/HydroTracker), de Ali Cem Çakmak, a partir da 2.0.1, em dezembro de 2026. O histórico original foi mantido neste repositório.

O código segue a [GNU GPL v3](LICENSE).

Os memes em `app/src/main/assets/memes` são de terceiros, pertencem aos seus donos e **não** estão cobertos por essa licença. Se uma imagem for sua e você quiser que ela saia, abra uma [issue](https://github.com/MattRahmeier/bebe-awa/issues).

---

### In English

Android water reminder with a straw-sipping kitten and memes. Portuguese, English and Spanish; no ads, no account, no tracking. Get the APK from [Releases](https://github.com/MattRahmeier/bebe-awa/releases/latest). A modified version of [HydroTracker](https://github.com/Econ01/HydroTracker), under the GPL v3; the meme images belong to their owners and are not covered by it.
