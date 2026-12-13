# ZEN AI

Assistente virtual da ZENTRIX. Projeto independente do ZENTRIX ONE, do Launcher e do Shimeji.

## O que a versão 0.3.0 faz

- Testar conexão em Ajustes, conversa contínua (opcional) e exemplos na tela inicial.

- Comandos no aparelho, sem IA: abrir apps e sites, câmera, configurações, lanterna, bateria,
  horas, alarme, temporizador, volume, rota, pesquisa e discador (a ligação é confirmada por você).

- Conversa por texto, com histórico guardado no aparelho (até 100 mensagens).
- Toque em **Falar** para ditar em português; a resposta pode ser lida em voz alta.
- ZEN em 2D com respiração e ondas enquanto escuta, processa ou fala.
- Backend na Vercel que guarda a chave da IA e exige um código de acesso.

## O que ainda não faz

Ativação por "ZEN", agenda, notificações, rotinas, WhatsApp, memória no Supabase,
assistente empresarial, rotinas, biometria, personagem 3D e outros provedores de IA.

## Limitações conhecidas

- A voz e o reconhecimento são os do Android; qualidade e voz masculina dependem do aparelho.
- O reconhecimento pode usar os serviços do Google (o áudio sai do aparelho).
- Sem internet, só o histórico fica disponível.
- O histórico e o código de acesso ficam na área privada do app, sem criptografia própria.
- O código de acesso é único e não há limite de gastos por usuário: defina um limite na conta da IA.
- O APK de teste usa assinatura temporária: desinstale antes de instalar uma nova versão.

## Estrutura

- `app/` — Android (Kotlin, Jetpack Compose).
- `backend/` — função `POST /api/chat` (TypeScript). Para outro provedor, implemente `Provider`.
- `.github/workflows/android.yml` — testa o backend e gera o APK.

## Instalação

1. Publique este projeto em um repositório privado no GitHub.
2. Na Vercel, importe o repositório com **Root Directory** = `backend`.
3. Em Environment Variables, cadastre `ANTHROPIC_API_KEY` e `ZEN_ACCESS_TOKEN`
   (veja `backend/.env.example`). A API é cobrada por uso.
4. No GitHub, aba Actions, baixe o artefato `zen-ai-teste` e instale no celular.
5. No app, em **Ajustes**, informe o endereço da Vercel e o código de acesso.

Testes do backend: `cd backend && npm install && npm test`.

## Plano

1. **Núcleo** (em andamento): interface, voz, IA; falta memória no Supabase e o GLB oficial.
2. Comandos do Android, lembretes e rotinas, com confirmação para ações sensíveis.
3. WhatsApp Business (Cloud API oficial), clientes, orçamentos, ZENTRIX ONE.
4. Ativação por voz, assistente padrão, proatividade, otimização.
5. Testes no Redmi Note 12, segurança e APK final assinado.

## Falta receber

GLB oficial do ZEN (de preferência com esqueleto; o modelo encontrado na pasta do Shimeji não
tem animações e tem cerca de 450 mil triângulos), logomarca em alta, textos sobre serviços e
preços, acessos ao Supabase e à Vercel (cadastrados pelo responsável, nunca enviados no chat) e
documentação do ZENTRIX ONE.
