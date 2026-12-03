# Cabide Atemporal — App Android (v1.1)

Gera a arte para o Instagram direto no celular e salva em:
**Galeria > Pictures > Cabide Atemporal**

O APK é compilado automaticamente pelo GitHub Actions (sem precisar de Android Studio).

---

## O que o app faz

- Tira a foto da roupa **pela câmera** (ou escolhe da galeria). Aceita até 4 fotos para vestido + sapato + acessórios.
- Veste as peças em uma modelo fixa: **branca, cabelo preto, olhos pretos, 1,55 m, adulta, 100% humana**.
- Corpo escolhido na hora: **Magro**, **Curvilíneo**, **G** ou **GG**.
- Estilo/pose escolhido na hora: **Casual**, **Elegante**, **Trabalho** ou **Lazer**.
- Pode completar o look com **acessórios combinando** (ligado por padrão; pode desligar).
- Sala premium com parede de fundo **branca + verde da logomarca**, logomarca aplicada intacta.
- **Uma placa pequena por peça** (ex.: vestido + sapato = 2 placas).
  - **Obrigatório:** descrição, código e tamanho.
  - **Valor e desconto são exclusivos:** se o carimbo "Até 50% OFF" estiver marcado, o valor NÃO aparece; se estiver desmarcado, o valor aparece e não há carimbo.
- **Prompt promocional estilo "Maiô Deep"**: cenário tropical (piscina azul-turquesa, palmeiras, luz solar), acessórios dourados, título em caligrafia, recorte da vista traseira, flor de hibisco e faixa roxa — com nome/código/tamanho/valor vindos do formulário.
- Carimbo **"Até 50% OFF"** opcional (fundo amarelo, letra preta).
- Modelo editável (padrão: branca, cabelo preto, olhos pretos, 1,55 m).
- A **logomarca oficial e as placas são sempre aplicadas pelo app**, no canto/lateral, sem cobrir a modelo. O Gemini não desenha textos nem logos.
- Saída vertical 9:16 (1080×1920) para stories/reels do Instagram.
- Cenário: parede curva em S, branca de um lado e verde exato do logo, piso claro neutro, luz difusa de estúdio.
- A **logomarca fica somente na parede**, em espaço livre, sem cobrir a modelo e sem estar na placa.

---

## 1. Antes de tudo

A chave do Gemini precisa ter **faturamento ativo** no Google Cloud:
https://aistudio.google.com/apikey → clique na chave → "Set up billing".

Modelo de imagem usado: `gemini-3.1-flash-image` (constante `MODELO_GEMINI` em `index.html`).

---

## 2. Subir o projeto para o GitHub

1. Crie uma conta em https://github.com
2. Crie um repositório novo chamado `cabide-app` (pode ser privado).
3. Abra o PowerShell nesta pasta e rode (troque `SEU_USUARIO` pelo seu usuário do GitHub):

```powershell
cd "C:\Users\Rebêlo\Documents\Projeto Padrão\cabide-app"
git init
git add .
git commit -m "app cabide atemporal v1.1 - camera, curvilineo, acessorios e placas multiplas"
git branch -M main
git remote add origin https://github.com/SEU_USUARIO/cabide-app.git
git push -u origin main
```

Se o GitHub pedir login, use o navegador ou um **Personal Access Token** como senha.

> Alternativa mais fácil: instale o **GitHub Desktop**, escolha `Add local repository`,
> selecione esta pasta, faça o primeiro commit e clique em `Publish repository`.

---

## 3. Baixar o APK

1. No repositório do GitHub, clique na aba **Actions**.
2. Clique no workflow **Gerar APK Cabide Atemporal** (última execução).
3. Aguarde terminar (5–10 minutos na primeira vez).
4. Em **Artifacts**, baixe **CabideAtemporal-APK** (um ZIP).
5. Extraia o ZIP — dentro está `CabideAtemporal.apk`.

---

## 4. Instalar no celular

1. Envie o APK para o celular (WhatsApp, e-mail, cabo ou Google Drive).
2. Toque no arquivo. O Android vai pedir permissão para instalar apps de fontes desconhecidas — permita.
3. Abra o app **Cabide Atemporal**.
4. Na primeira foto, permita o uso da **câmera**.

---

## 5. Usar o app

1. Em **1. Chave do Gemini**, cole sua chave e toque em **Salvar chave** (e em **Testar chave** para conferir).
2. Em **2. Foto da roupa**, toque em **Tirar foto** (ou escolha da galeria). Repita para outras peças se quiser.
3. Em **3. Corpo da modelo**, escolha **Magro**, **Curvilíneo**, **G** ou **GG**.
4. Em **4. Peças e placas**, preencha **descrição, código e tamanho** (obrigatórios). O **valor é opcional** — deixe em branco se não quiser que apareça. Use **+ Adicionar peça** para vestido, sapato, bolsa etc. Cada peça vira uma placa.
5. Marque **Carimbo "Até 50% OFF"** se quiser o selo na arte.
6. Mantenha **Completar o look com acessórios** marcado se quiser que o app combine acessórios com a roupa.
7. Toque em **Gerar arte**.
7. A arte aparece como prévia e é salva automaticamente em **Pictures/Cabide Atemporal**.

---

## Arquivos do projeto

- `app/src/main/assets/index.html` — formulário, captura, chamada ao Gemini e montagem das placas com logo.
- `app/src/main/java/com/cabide/atemporal/MainActivity.kt` — câmera via FileProvider e salvamento na galeria via MediaStore.
- `app/src/main/AndroidManifest.xml` — permissão de câmera e FileProvider.
- `app/src/main/res/xml/file_paths.xml` — caminho temporário da foto da câmera.
- `.github/workflows/build.yml` — compilação automática do APK.
