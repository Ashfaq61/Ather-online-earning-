# Free AI provider setup

AETHER exposes NVIDIA NIM and Cloudflare Workers AI as optional provider slots in API Provider Hub. These providers use the existing encrypted API-slot vault and OpenAI-compatible chat transport.

## NVIDIA NIM

1. Create an account at https://build.nvidia.com/.
2. Generate an NVIDIA API key in the NVIDIA developer portal.
3. Add a provider slot with type **NVIDIA NIM**.
4. Use base URL `https://integrate.api.nvidia.com/v1/chat/completions`.
5. Start with model ID `meta/llama-3.1-8b-instruct`. If the catalog or account no longer exposes it, use a currently available chat model shown by NVIDIA and test the slot.

NVIDIA's developer access and rate limits can change by model, account, and region. Do not treat the free developer access as unlimited or guaranteed.

## Cloudflare Workers AI

1. Open https://dash.cloudflare.com/ and select the account that has Workers AI enabled.
2. Create an API token with the minimum Workers AI permissions required for inference.
3. Copy the Cloudflare Account ID.
4. Add a provider slot with type **Cloudflare Workers AI**.
5. Replace `ACCOUNT_ID` in the base URL with the account ID:
   `https://api.cloudflare.com/client/v4/accounts/ACCOUNT_ID/ai/v1/chat/completions`
6. Save the API token as the slot key and use model ID `@cf/meta/llama-3.1-8b-instruct`. Test the slot before making it primary.

Cloudflare's published free allocation is subject to its current plan terms and model-specific availability. The account ID belongs in the endpoint URL; the API token belongs in the encrypted key field.

## Quota and safety notes

- Multiple keys for one provider/account do not multiply that provider's quota.
- AETHER can fail over between separately configured provider slots when one is unavailable or rate-limited; this is not a way to bypass provider limits.
- Keep paid providers disabled unless the account owner explicitly chooses to enable them.
- A model's presence in a catalog does not guarantee free inference or availability in every region. Test each slot and check the provider dashboard for current limits.
