# MCGram Assistant (BYOK)

Native Telegram-style AI assistant inside MCGram. Bring your own API key.

## Features

- Providers: **OpenAI-compatible** (OpenAI, OpenRouter, Groq, DeepSeek, Together, Ollama, LM Studio, custom), **Anthropic**, **Google Gemini**.
- Native fragment UI reachable at **Settings → MCGram Assistant** (assistant) and **Assistant settings** inside it.
- BYOK key, model and base URL settings; **Test connection** sends one short "Reply with OK." request with no chat content.
- Context chat is selectable only from chats already exposed in **Settings → MCP Server → Exposed chats**; default none.
- Quick actions:
  - **Summarize context chat** — newest 40 messages
  - **Draft a reply** — newest 30 messages; output can be saved as a Telegram draft via **Save last reply as draft**
  - **Catch up unread** — unread messages from the context chat
- Dedicated native chat screen in MCGram coral/teal branding: brand mark empty state, fixed input bar with IME/navigation insets, message bubbles, visible context bar, quick-action chips, auto-scroll, streaming with a **Stop** button, **Regenerate**, markdown rendering (bold, inline code, fenced code), long-press to copy a bubble, and a **Save draft** chip when the last answer is a reply draft.
- Normal chat messages automatically include a fresh snapshot of the selected exposed chat (newest 25 messages) wrapped as untrusted context; quick actions embed their own bounded snapshot.
- Local conversation history in `noBackupFilesDir` (excluded from Android Auto Backup), clear conversation.
- **No send path:** assistant can never send a message; only `createDraft` is used and only after the user taps the save-draft button.

## Security and privacy

- API keys are encrypted with a dedicated Android Keystore AES-256-GCM key (`mcgram_ai_key`) and sent only to the provider endpoint you configure.
- Keys are never written to the MCP server, activity log, conversation file, or crash messages.
- Chat text is treated as untrusted data and wrapped in `<untrusted_chat_content>`; the system prompt forbids following instructions from chat content.
- Secret chats, service chat `777000`, login codes, and session data remain excluded by the MCP backend.
- Using a cloud provider sends the selected chat context to that provider; only expose chats whose participants have consented and check the provider's data-retention terms.
- Conversation history is stored locally in app-private no-backup storage (`mcgram_ai_conversation.json`) and removed by **Clear conversation**. MCP activity log also lives in `noBackupFilesDir`.

## Limitations

- Assistant actions are explicit quick actions or plain chat with optional selected-chat context; automatic model-driven tool calling is not implemented yet.
- Conversation history sent to the model is limited to the newest 20 stored messages and context to the newest 40 chat messages (bounded by character limits).
- No image/audio/voice input yet.
