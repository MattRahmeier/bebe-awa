<div align="center">
  <img src="screenshots/logo.svg" alt="Gatinho bebendo água de canudinho" width="140">
  <h1>Bebe Awa</h1>
  <p><strong>Lembrete de água para Android, com um tempero especial.</strong></p>
  <p>O tempero: um gatinho de canudinho, memes que cobram e trilhas sonoras de fase aquática.</p>
  <p>
    <a href="https://github.com/MattRahmeier/bebe-awa/releases/latest/download/BebeAwa.apk"><img src="https://img.shields.io/badge/Baixar_APK-4F9AA8?style=for-the-badge&logo=android&logoColor=white" alt="Baixar o APK"></a>
  </p>
  <p>Android 8 ou mais novo · Grátis · Sem anúncios · Sem conta</p>
  <p><strong>Português</strong> · <a href="README.en.md">English</a></p>
</div>

| Quanto falta | Hora da água | Um som para a alma |
|:---:|:---:|:---:|
| <img src="screenshots/inicio.jpg" alt="Tela inicial: copo com 200 ml, quanto falta e a próxima pausa para água" width="230"> | <img src="screenshots/lembrete.jpg" alt="Lembrete em tela cheia com um meme de gato e botões para registrar 200, 300 ou 500 ml" width="230"> | <img src="screenshots/som.jpg" alt="Depois de registrar: garrafa enchendo e um vídeo com música de jogo" width="230"> |

## Por que existe

Quem esquece de beber água também aprende a ignorar o lembrete.
O Bebe Awa tenta ser difícil de ignorar e fácil de responder: chega um meme, você toca em "+200 ml" e pronto, sem abrir o app.

## O que ele faz

### Lembra
- Avisa entre a hora de acordar e a de dormir, com um meme diferente e um sino curto.
- Com o celular bloqueado, pode mostrar o lembrete em tela cheia.
- Para de lembrar quando a meta é batida, e tem "Pausar hoje" para os dias difíceis.
- Precisa de algo mais insistente? Ele cria alarmes diários no app Relógio do celular.

### Registra
- Um toque na notificação, no widget ou na tela inicial.
- Água, café, chá, refrigerante, energético, leite, suco, água de coco e outras bebidas.
- Histórico, estatísticas e integração opcional com o Health Connect.

### Tempera
- 24 memes de fábrica, e você pode adicionar os seus.
- A cada registro, um copo ou garrafa enche na tela, com uma dica boba ou uma curiosidade.
- Às vezes a dica é *"Que tal um som para hidratar a alma?"*, com música de Zelda, Sonic, Pokémon, Ponyo, Bob Esponja e companhia.

### Fica na tela inicial

<img src="screenshots/widget.jpg" alt="Widget com o que já foi bebido, a próxima pausa, um meme e botões de 200 ml, 500 ml e 1 litro" width="420">

O widget mostra o progresso, a próxima pausa e o mesmo meme do último lembrete.

## Instalar

1. [Baixe o BebeAwa.apk](https://github.com/MattRahmeier/bebe-awa/releases/latest/download/BebeAwa.apk) no celular e abra o arquivo.
2. Se o Android pedir, permita a instalação de fontes desconhecidas.
3. Responda às perguntas da abertura. Elas servem para calcular a sua meta.
4. Vá em **Ajustes > Notificações** e toque em **Testar lembrete agora**.

Para atualizar, baixe a versão nova e instale por cima. O histórico continua lá.

### Se algo não funcionar

| Problema | O que fazer |
|---|---|
| O lembrete atrasa ou não chega | Em Ajustes > Notificações, toque em **Permitir** na economia de bateria. |
| O lembrete chega sem som | Confira a chave **Som** e o volume de *notificações* do aparelho. No silencioso, ele não toca. |
| A tela cheia não aparece | Ela só abre com o celular bloqueado. Com a tela ligada, o lembrete aparece no topo. |
| Os vídeos sumiram | Eles precisam de internet. Sem conexão, ficam só as dicas em texto. |
| Quero apagar um alarme | Os alarmes criados ficam no app Relógio. Apague por lá. |

## Como a meta é calculada

O ponto de partida é a referência da EFSA, a autoridade europeia de segurança alimentar: 1,6 L de bebidas por dia para mulheres e 2,0 L para homens. Depois o app ajusta:

| Fator | Ajuste |
|---|---|
| Peso | 10 ml por quilo acima ou abaixo da referência |
| Atividade física | de +100 ml (leve) a +600 ml (muito intensa) |
| Calor e umidade na sua cidade | até +750 ml; dias frios não reduzem |
| Limites | sempre entre 1,5 L e 4,0 L |

Você pode mudar a meta à mão, e o app respeita.
Todas as bebidas contam pelo volume: 250 ml de café são 250 ml na meta.

O cálculo completo e os estudos estão em [Fontes e pesquisas](app/src/main/assets/sources-pt.md).

> [!IMPORTANT]
> A meta é uma estimativa para adultos saudáveis, não orientação médica.
> Na gravidez, na amamentação, com problemas nos rins, no coração ou no fígado, ou com remédios que mexem com líquidos, siga o que seu médico disser.

## Privacidade

Perfil, registros e fotos ficam no aparelho. O app não tem servidor, conta, anúncios nem rastreamento, e não usa GPS.
Se o backup do Google estiver ligado no celular, o Android pode incluir os dados do app nele. O Health Connect só recebe registros se você ativar.

A internet serve para duas coisas:

| Serviço | Quando | O que é enviado |
|---|---|---|
| [Open-Meteo](https://open-meteo.com/) | Se você informar uma cidade | O nome da cidade e as coordenadas dela |
| YouTube | Quando aparece uma dica com vídeo | O que o player do YouTube coleta normalmente |

Lembretes, registros, widgets e dicas em texto funcionam sem internet. A previsão do tempo fica guardada por até 16 dias.

## Para quem programa

Kotlin, Jetpack Compose com Material 3, Glance nos widgets, Room e DataStore.
Para compilar, use o Android Studio (ou JDK 21) com o Android SDK 37.

```bash
git clone https://github.com/MattRahmeier/bebe-awa.git
cd bebe-awa
./gradlew :app:testPlayDebugUnitTest    # testes
./gradlew :app:assembleFdroidRelease    # APK em app/build/outputs/apk/fdroid/release/
```

| Onde (em `app/src/main`) | O quê |
|---|---|
| `java/.../notifications` | Lembretes, tela cheia e alarmes no Relógio |
| `java/.../widgets` | Widgets da tela inicial |
| `java/.../presentation/drink` | Animação do registro, dicas e lista de músicas |
| `java/.../data/weather` | Previsão do tempo e uso sem internet |
| `../memes/assets/memes` e `../play/assets/memes` | Imagens dos lembretes (GitHub e Play Store) |
| `res/values`, `values-pt`, `values-es` | Textos em inglês, português e espanhol |

O APK que você compila usa a chave da sua máquina. Por isso, ele não instala por cima do APK baixado daqui.

Encontrou um problema ou teve uma ideia? [Abra uma issue](https://github.com/MattRahmeier/bebe-awa/issues).

## Créditos e licença

O Bebe Awa é uma versão modificada do [HydroTracker](https://github.com/Econ01/HydroTracker) 2.0.1, de **Ali Cem Çakmak**. As mudanças começaram em dezembro de 2026, e o histórico original foi mantido aqui.

O código segue a [GNU GPL v3](LICENSE): você pode usar, estudar, modificar e compartilhar, mantendo a mesma licença.

Os memes são de terceiros, pertencem aos seus donos e **não** fazem parte dessa licença. Se uma imagem for sua e você quiser que ela saia, [abra uma issue](https://github.com/MattRahmeier/bebe-awa/issues).
