import { createClient } from "npm:@supabase/supabase-js@2";
import { createHash } from "node:crypto";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function reply(status: number, payload: Record<string, unknown>) {
  return new Response(JSON.stringify(payload), { status, headers: corsHeaders });
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return reply(405, { error: "Method not allowed" });

  try {
    const authorization = request.headers.get("Authorization");
    if (!authorization?.startsWith("Bearer ")) {
      return reply(401, { error: "Supabase sign-in is required." });
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const clientId = Deno.env.get("TERABOX_CLIENT_ID");
    const clientSecret = Deno.env.get("TERABOX_CLIENT_SECRET");
    const privateSecret = Deno.env.get("TERABOX_PRIVATE_SECRET");
    if (!supabaseUrl || !supabaseAnonKey || !clientId || !clientSecret || !privateSecret) {
      return reply(503, { error: "TeraBox server secrets are not configured." });
    }

    const supabase = createClient(supabaseUrl, supabaseAnonKey, {
      global: { headers: { Authorization: authorization } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: userData, error: userError } = await supabase.auth.getUser();
    if (userError || !userData.user) return reply(401, { error: "Supabase session is invalid." });

    const input = await request.json();
    const code = typeof input.code === "string" ? input.code.trim() : "";
    const requestedClientId = typeof input.client_id === "string" ? input.client_id.trim() : "";
    if (!code || !requestedClientId || requestedClientId !== clientId) {
      return reply(400, { error: "The TeraBox authorization code or Client ID is invalid." });
    }

    const timestamp = Math.floor(Date.now() / 1000).toString();
    const sign = createHash("md5")
      .update(clientId + "_" + timestamp + "_" + clientSecret + "_" + privateSecret)
      .digest("hex");

    const tokenBody = new URLSearchParams({
      client_id: clientId,
      client_secret: clientSecret,
      grant_type: "authorization_code",
      code,
      timestamp,
      sign,
    });
    const tokenResponse = await fetch("https://www.terabox.com/oauth/gettoken", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded", "Accept": "application/json" },
      body: tokenBody,
    });
    const tokenPayload = await tokenResponse.json();
    const tokenData = tokenPayload?.data;
    if (!tokenResponse.ok || tokenPayload?.errno !== 0 || !tokenData?.access_token) {
      return reply(400, { error: tokenPayload?.show_msg || "TeraBox rejected the authorization code." });
    }

    const infoBody = new URLSearchParams({ access_token: tokenData.access_token });
    const infoResponse = await fetch("https://www.terabox.com/oauth/tokeninfo", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded", "Accept": "application/json" },
      body: infoBody,
    });
    const infoPayload = await infoResponse.json();
    const info = infoPayload?.data;
    if (!infoResponse.ok || infoPayload?.errno !== 0 || !info?.api_domain) {
      return reply(400, { error: infoPayload?.show_msg || "TeraBox token information could not be loaded." });
    }

    return reply(200, {
      data: {
        access_token: tokenData.access_token,
        refresh_token: tokenData.refresh_token || "",
        expires_in: Number(tokenData.expires_in || info.expires_in || 172800),
        user_id: String(info.user_id || ""),
        api_domain: String(info.api_domain),
        upload_domain: String(info.upload_domain || info.api_domain),
      },
    });
  } catch (_error) {
    // Never log OAuth codes, access tokens, or application secrets.
    return reply(500, { error: "TeraBox authorization failed. Check the Edge Function logs for a request ID." });
  }
});
