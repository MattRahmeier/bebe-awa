# Como enviar o Bebe Awa para a Play Store

As telas do Play Console mudam de vez em quando. Se um nome estiver diferente, procure o mais parecido.

## 1. Gerar o pacote

No PowerShell, na pasta do projeto:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\play-release.ps1
```

Na primeira vez ele cria a sua chave de envio e pede uma senha. O resultado é `play-store\BebeAwa.aab`.
**Guarde uma cópia de `signing_keys\upload-keystore` e da senha.** Esses arquivos não vão para o GitHub.

## 2. Criar a conta

Em https://play.google.com/console, com taxa única de inscrição e verificação de identidade.
O e-mail de contato que você informar fica público na página do app. Considere usar um só para isso.

## 3. Criar o app

- Nome: `Bebe Awa: lembrete de água`
- Idioma padrão: Português (Brasil)
- Tipo: App, gratuito
- Categoria: Saúde e fitness

## 4. Página da loja

- Textos nos três idiomas: [textos.md](textos.md)
- Imagens: pasta [graficos](graficos) (ícone, destaque e cinco telas)

## 5. Conteúdo do app

São sugestões pelo que o app faz hoje. Quem declara é você, então confira cada uma.

| Formulário | Resposta sugerida |
|---|---|
| Política de privacidade | `https://mattrahmeier.github.io/bebe-awa/privacidade` |
| Acesso ao app | Todas as funções estão disponíveis sem login |
| Anúncios | Não tem anúncios próprios. Os vídeos usam o player do YouTube, que pode mostrar os dele |
| Público-alvo | 18 anos ou mais (a meta é calculada para adultos) |
| Apps de saúde | Acompanhamento de hidratação ou nutrição. Não é dispositivo médico. Não usa Health Connect |
| Tela cheia (USE_FULL_SCREEN_INTENT) | O app **não** é de alarme nem de chamadas. Usa para mostrar o lembrete de água com o celular bloqueado, com autorização da pessoa |
| Governo, finanças, notícias | Não |
| Classificação de conteúdo | Utilidade, sem violência, sexo, drogas ou apostas. Exibe vídeos do YouTube escolhidos pelo app; não há conversa entre pessoas |

### Segurança dos dados

O perfil e os registros ficam no aparelho, então não contam como coletados. O que sai:

| Dado | Por quê | Sugestão |
|---|---|---|
| Local aproximado | A cidade digitada vai ao Open-Meteo | Coletado, opcional, para o funcionamento do app |
| Interações com o app e IDs do dispositivo | Player do YouTube dentro das dicas | Coletado pelo player. Confira o que o Google informa sobre o player incorporado |

- Dados criptografados em trânsito: sim
- Conta para excluir: o app não tem contas

## 6. Testes e publicação

1. Envie o `.aab` primeiro para o **teste interno**, instale pelo link e use por um ou dois dias.
2. Conta pessoal nova: crie um **teste fechado** com pelo menos 12 pessoas inscritas por 14 dias seguidos. É [exigência do Google](https://support.google.com/googleplay/android-developer/answer/14151465?hl=pt-BR).
3. Depois disso, peça o acesso à produção e envie para revisão.

## Bom saber

- **Assinaturas diferentes:** a versão da Play Store não instala por cima do APK do GitHub. Para trocar, exporte em Ajustes > Seus dados, desinstale, instale a outra e importe.
- **Próximas versões:** cada envio precisa de um número maior em `configuredVersionCode`, no `app/build.gradle.kts`.
- **Risco que sobra:** as músicas são vídeos do YouTube, muitos enviados por fãs. O app usa o player oficial, mas a revisão pode questionar.
