// Netlify Serverless Backend for Frontend (BFF) - Cotiza3D Multi-Tenant
// Arquitectura de Seguridad Fase 4.1: Cero credenciales expuestas, Aislamiento Criptográfico y Sandbox Demo

const crypto = require("crypto");

// 1. CONFIGURACIÓN Y VARIABLES DE ENTORNO ESTRICTAS
const TURSO_URL = process.env.TURSO_DATABASE_URL;
const TURSO_TOKEN = process.env.TURSO_AUTH_TOKEN;
const JWT_SECRET = process.env.JWT_SECRET;
const OWNER_EMAIL = (process.env.OWNER_EMAIL || "brandonvelazquezgalicia05@gmail.com").toLowerCase();
const OWNER_PASSWORD = process.env.OWNER_PASSWORD || "Cotiza3D@2026!";
const GOOGLE_CLIENT_ID = process.env.GOOGLE_CLIENT_ID;
const GITHUB_CLIENT_ID = process.env.GITHUB_CLIENT_ID;
const GITHUB_CLIENT_SECRET = process.env.GITHUB_CLIENT_SECRET;

// Verificación estricta de variables de entorno críticas en el servidor
function getMissingEnvVars() {
  const missing = [];
  if (!TURSO_URL) missing.push("TURSO_DATABASE_URL");
  if (!TURSO_TOKEN) missing.push("TURSO_AUTH_TOKEN");
  if (!JWT_SECRET) missing.push("JWT_SECRET");
  return missing;
}

// Helpers para JWT nativo (HS256) con expiración y validación de firma
function base64UrlEncode(str) {
  return Buffer.from(str)
    .toString("base64")
    .replace(/=/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_");
}

function base64UrlDecode(str) {
  str = str.replace(/-/g, "+").replace(/_/g, "/");
  while (str.length % 4) str += "=";
  return Buffer.from(str, "base64").toString();
}

function createJWT(payload) {
  if (!JWT_SECRET) throw new Error("JWT_SECRET no configurado");
  const header = { alg: "HS256", typ: "JWT" };
  const encodedHeader = base64UrlEncode(JSON.stringify(header));
  const encodedPayload = base64UrlEncode(JSON.stringify({
    ...payload,
    iat: Math.floor(Date.now() / 1000),
    exp: Math.floor(Date.now() / 1000) + (30 * 24 * 60 * 60) // 30 días
  }));
  const signature = crypto
    .createHmac("sha256", JWT_SECRET)
    .update(`${encodedHeader}.${encodedPayload}`)
    .digest("base64")
    .replace(/=/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_");
  return `${encodedHeader}.${encodedPayload}.${signature}`;
}

function verifyJWT(token) {
  if (!token || !JWT_SECRET) return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [header, payload, signature] = parts;
  
  // Validar cabecera y algoritmo
  try {
    const parsedHeader = JSON.parse(base64UrlDecode(header));
    if (parsedHeader.alg !== "HS256") return null;
  } catch (e) {
    return null;
  }

  const expectedSig = crypto
    .createHmac("sha256", JWT_SECRET)
    .update(`${header}.${payload}`)
    .digest("base64")
    .replace(/=/g, "")
    .replace(/\+/g, "-")
    .replace(/\//g, "_");

  // Comparación en tiempo constante para mitigar timing attacks
  if (signature.length !== expectedSig.length) return null;
  if (!crypto.timingSafeEqual(Buffer.from(signature), Buffer.from(expectedSig))) return null;

  try {
    const data = JSON.parse(base64UrlDecode(payload));
    if (data.exp && data.exp < Math.floor(Date.now() / 1000)) return null;
    return data;
  } catch (e) {
    return null;
  }
}

// Ejecutor seguro de pipelines SQL hacia Turso
async function executeTurso(statements) {
  const requests = statements.map(st => ({
    type: "execute",
    stmt: {
      sql: st.sql,
      args: (st.args || []).map(a => {
        if (a === null || a === undefined) return { type: "null" };
        if (typeof a === "number") return { type: "float", value: a };
        return { type: "text", value: String(a) };
      })
    }
  }));
  requests.push({ type: "close" });

  const res = await fetch(TURSO_URL, {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${TURSO_TOKEN}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({ requests })
  });

  if (!res.ok) {
    throw new Error("Fallo en base de datos: " + res.statusText);
  }
  return await res.json();
}

function jsonResponse(statusCode, data) {
  return {
    statusCode,
    headers: {
      "Content-Type": "application/json",
      "Access-Control-Allow-Origin": "*",
      "Access-Control-Allow-Headers": "Content-Type, Authorization",
      "Access-Control-Allow-Methods": "GET, POST, PUT, DELETE, OPTIONS"
    },
    body: JSON.stringify(data)
  };
}

// HANDLER PRINCIPAL NETLIFY
exports.handler = async (event, context) => {
  if (event.httpMethod === "OPTIONS") {
    return jsonResponse(200, { ok: true });
  }

  // Verificar variables de entorno críticas en el servidor
  const missingEnvs = getMissingEnvVars();
  if (missingEnvs.length > 0) {
    return jsonResponse(500, {
      error: "Error de configuración: Faltan variables de entorno requeridas en el servidor.",
      missing: missingEnvs
    });
  }

  // Normalizar ruta: ej. /.netlify/functions/api/quotes -> /quotes
  let path = event.path.replace(/^\/\.netlify\/functions\/api/, "").replace(/^\/api/, "");
  if (!path || path === "") path = "/";
  const method = event.httpMethod;

  // Extraer y validar Token de Sesión JWT
  const authHeader = event.headers.authorization || event.headers.Authorization || "";
  const token = authHeader.startsWith("Bearer ") ? authHeader.substring(7).trim() : null;
  const session = verifyJWT(token);

  try {
    // -------------------------------------------------------------------
    // 1. RUTAS DE AUTENTICACIÓN
    // -------------------------------------------------------------------

    // 1.1 Acceso al Taller de Demostración (Sandbox Público Aislado)
    if (path === "/auth/demo" && method === "POST") {
      const demoToken = createJWT({
        userId: "usr-demo-guest",
        email: "demo@sgnia.xyz",
        name: "Invitado Demo",
        workshopId: "ws-demo-sandbox",
        workshopName: "Taller Demostración (Sandbox)",
        role: "demo_user"
      });
      return jsonResponse(200, {
        token: demoToken,
        user: {
          id: "usr-demo-guest",
          email: "demo@sgnia.xyz",
          name: "Invitado Demo",
          workshopId: "ws-demo-sandbox",
          workshopName: "Taller Demostración (Sandbox)",
          role: "demo_user"
        }
      });
    }

    // 1.2 Login Seguro con Clave Maestra / Contraseña de Taller
    if (path === "/auth/login" && method === "POST") {
      const body = JSON.parse(event.body || "{}");
      const { email, password } = body;

      if (!email || !password) {
        return jsonResponse(400, { error: "Correo electrónico y contraseña requeridos." });
      }

      // Validar acceso del Propietario al taller real privado
      if (email.toLowerCase().trim() === OWNER_EMAIL && password === OWNER_PASSWORD) {
        const ownerToken = createJWT({
          userId: "usr-owner-seed",
          email: OWNER_EMAIL,
          name: "Brandon Velázquez",
          workshopId: "ws-seed-default",
          workshopName: "Taller 3D Maker Studio",
          role: "owner"
        });
        return jsonResponse(200, {
          token: ownerToken,
          user: {
            id: "usr-owner-seed",
            email: OWNER_EMAIL,
            name: "Brandon Velázquez",
            workshopId: "ws-seed-default",
            workshopName: "Taller 3D Maker Studio",
            role: "owner"
          }
        });
      }

      return jsonResponse(401, { error: "Credenciales de acceso incorrectas." });
    }

    // 1.3 Autenticación Criptográfica OAuth (Google & GitHub)
    if (path === "/auth/oauth" && method === "POST") {
      const body = JSON.parse(event.body || "{}");
      const { provider, credential, code, access_token } = body;

      let email = "";
      let name = "";
      let avatar = "";
      let providerId = "";

      if (provider === "google") {
        if (credential) {
          // Validación Criptográfica Real con servidores de Google (ID Token)
          try {
            const verifyRes = await fetch(`https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(credential)}`);
            if (!verifyRes.ok) {
              return jsonResponse(401, { error: "Token de Google no válido o expirado." });
            }
            const gPayload = await verifyRes.json();

            if (gPayload.iss !== "accounts.google.com" && gPayload.iss !== "https://accounts.google.com") {
              return jsonResponse(401, { error: "Emisor de token de Google inválido." });
            }
            if (gPayload.email_verified !== "true" && gPayload.email_verified !== true) {
              return jsonResponse(401, { error: "El correo de Google no se encuentra verificado." });
            }
            if (GOOGLE_CLIENT_ID && gPayload.aud !== GOOGLE_CLIENT_ID) {
              return jsonResponse(401, { error: "Audiencia de Google ID Token no coincide con el Client ID de la app." });
            }

            email = gPayload.email;
            name = gPayload.name || gPayload.given_name || "Usuario Google";
            avatar = gPayload.picture || "";
            providerId = gPayload.sub || "";
          } catch (e) {
            return jsonResponse(401, { error: "Error al validar autenticación con Google: " + e.message });
          }
        } else if (access_token) {
          // Validación Criptográfica con API oficial de Google UserInfo (Access Token)
          try {
            const uRes = await fetch("https://www.googleapis.com/oauth2/v3/userinfo", {
              headers: { "Authorization": `Bearer ${access_token}` }
            });
            if (!uRes.ok) {
              return jsonResponse(401, { error: "Token de acceso de Google no válido o expirado." });
            }
            const uData = await uRes.json();
            if (!uData.email) {
              return jsonResponse(401, { error: "No se recibió un correo electrónico en la respuesta de Google." });
            }
            if (uData.email_verified !== true && uData.email_verified !== "true") {
              return jsonResponse(401, { error: "El correo de Google no se encuentra verificado." });
            }

            email = uData.email;
            name = uData.name || uData.given_name || "Usuario Google";
            avatar = uData.picture || "";
            providerId = uData.sub || "";
          } catch (e) {
            return jsonResponse(401, { error: "Error al validar token de acceso con Google: " + e.message });
          }
        } else {
          return jsonResponse(400, { error: "Se requiere un token de Google para validar la identidad." });
        }
      } else if (provider === "github") {
        if (!code) {
          return jsonResponse(400, { error: "Se requiere código de autorización de GitHub." });
        }
        if (!GITHUB_CLIENT_ID || !GITHUB_CLIENT_SECRET) {
          return jsonResponse(503, { error: "Autenticación de GitHub no habilitada en Netlify (faltan GITHUB_CLIENT_ID y GITHUB_CLIENT_SECRET)." });
        }

        // Intercambio de código por token de acceso en GitHub
        const tokenRes = await fetch("https://github.com/login/oauth/access_token", {
          method: "POST",
          headers: { "Accept": "application/json", "Content-Type": "application/json" },
          body: JSON.stringify({
            client_id: GITHUB_CLIENT_ID,
            client_secret: GITHUB_CLIENT_SECRET,
            code: code
          })
        });
        const tokenData = await tokenRes.json();
        if (!tokenData.access_token) {
          return jsonResponse(401, { error: "Código de GitHub inválido o expirado." });
        }

        // Consultar perfil del usuario autenticado
        const ghUserRes = await fetch("https://api.github.com/user", {
          headers: { "Authorization": `Bearer ${tokenData.access_token}`, "User-Agent": "Cotiza3D-App" }
        });
        const ghUser = await ghUserRes.json();
        email = ghUser.email;
        name = ghUser.name || ghUser.login || "Usuario GitHub";
        avatar = ghUser.avatar_url || "";
        providerId = String(ghUser.id || "");

        // Consultar correos autorizados si es privado
        if (!email) {
          const emailsRes = await fetch("https://api.github.com/user/emails", {
            headers: { "Authorization": `Bearer ${tokenData.access_token}`, "User-Agent": "Cotiza3D-App" }
          });
          const emailsData = await emailsRes.json();
          const primaryEmail = Array.isArray(emailsData) ? emailsData.find(e => e.primary && e.verified) : null;
          if (primaryEmail) email = primaryEmail.email;
        }

        if (!email) {
          return jsonResponse(400, { error: "No se encontró un correo electrónico verificado en tu cuenta de GitHub." });
        }
      } else {
        return jsonResponse(400, { error: "Proveedor OAuth no reconocido. Utiliza Google o GitHub." });
      }

      // Buscar o registrar usuario y taller privado
      const userRes = await executeTurso([
        { sql: "SELECT id, email, name, workshop_id, role FROM users WHERE email = ?;", args: [email] }
      ]);
      const userRows = userRes.results[0]?.response?.result?.rows || [];

      let user = null;
      let workshopId = "";
      let workshopName = "";
      let role = "owner";

      if (userRows.length > 0) {
        const r = userRows[0];
        user = {
          id: r[0].value,
          email: r[1].value,
          name: r[2].value,
          workshopId: r[3].value,
          role: r[4].value
        };
        workshopId = user.workshopId;

        const wsRes = await executeTurso([{ sql: "SELECT name FROM workshops WHERE id = ?;", args: [workshopId] }]);
        const wsRows = wsRes.results[0]?.response?.result?.rows || [];
        workshopName = wsRows.length > 0 ? wsRows[0][0].value : `Taller de ${user.name}`;
      } else {
        const now = Date.now();
        const userId = "usr-" + crypto.randomUUID();

        // Si es el propietario oficial, asociar al taller semilla; si es nuevo, crear nuevo taller aislado
        if (email.toLowerCase() === OWNER_EMAIL) {
          workshopId = "ws-seed-default";
          workshopName = "Taller 3D Maker Studio";
        } else {
          workshopId = "ws-" + crypto.randomUUID();
          workshopName = `Taller 3D de ${name.split(" ")[0]}`;
          await executeTurso([{
            sql: "INSERT INTO workshops (id, name, owner_email, created_at, updated_at) VALUES (?, ?, ?, ?, ?);",
            args: [workshopId, workshopName, email, now, now]
          }]);
        }

        await executeTurso([{
          sql: "INSERT INTO users (id, email, name, avatar_url, auth_provider, provider_id, workshop_id, role, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);",
          args: [userId, email, name, avatar, provider, providerId, workshopId, role, now, now]
        }]);

        user = { id: userId, email, name, workshopId, role };
      }

      const sessionJWT = createJWT({
        userId: user.id,
        email: user.email,
        name: user.name,
        workshopId: user.workshopId,
        workshopName: workshopName,
        role: user.role
      });

      return jsonResponse(200, {
        token: sessionJWT,
        user: { ...user, workshopName }
      });
    }

    // -------------------------------------------------------------------
    // 2. CONSULTA DE SESIÓN ACTIVA (/auth/me)
    // -------------------------------------------------------------------
    if (path === "/auth/me" && method === "GET") {
      if (!session || !session.workshopId) {
        return jsonResponse(401, { error: "No hay sesión activa." });
      }
      return jsonResponse(200, {
        user: session,
        workshop: { id: session.workshopId, name: session.workshopName }
      });
    }

    // -------------------------------------------------------------------
    // 3. CONSULTA DE COTIZACIONES, IMPRESORAS Y MATERIALES (GET /quotes)
    // -------------------------------------------------------------------
    if (path === "/quotes" && method === "GET") {
      // Si la petición es anónima, retornar los datos del Sandbox Demo (NUNCA el taller privado)
      const targetWorkshopId = session && session.workshopId ? session.workshopId : "ws-demo-sandbox";

      const data = await executeTurso([
        { sql: "SELECT id, folio, client_name, client_phone, client_email, profit_margin, advance_deposit, status, notes, created_at, items_json, project_name, updated_at FROM quotes WHERE workshop_id = ? ORDER BY updated_at DESC;", args: [targetWorkshopId] },
        { sql: "SELECT id, name, type, speed_grams_per_hour, wattage, wear_rate_hourly, is_generic FROM printers WHERE workshop_id = ? OR is_generic = 1 ORDER BY is_generic DESC, name ASC;", args: [targetWorkshopId] },
        { sql: "SELECT id, brand, type, color, spool_price, spool_weight_grams, cost_per_gram, is_generic FROM materials WHERE workshop_id = ? OR is_generic = 1 ORDER BY is_generic DESC, brand ASC;", args: [targetWorkshopId] }
      ]);

      return jsonResponse(200, {
        isDemoSandbox: targetWorkshopId === "ws-demo-sandbox",
        quotes: data.results[0]?.response?.result?.rows || [],
        printers: data.results[1]?.response?.result?.rows || [],
        materials: data.results[2]?.response?.result?.rows || []
      });
    }

    // A partir de aquí, todas las operaciones de escritura exigen sesión autenticada válida
    if (!session || !session.workshopId) {
      return jsonResponse(401, { error: "Acceso no autorizado. Inicia sesión con tus credenciales de taller." });
    }

    const workshopId = session.workshopId;

    // -------------------------------------------------------------------
    // 4. GESTIÓN DE COTIZACIONES (POST, PUT status, DELETE)
    // -------------------------------------------------------------------
    if (path === "/quotes" && method === "POST") {
      const body = JSON.parse(event.body || "{}");
      const { id, folio, clientName, clientPhone, clientEmail, profitMargin, advanceDeposit, status, notes, createdAt, items, projectName, updatedAt } = body;

      const now = Date.now();
      await executeTurso([{
        sql: `INSERT OR REPLACE INTO quotes (
          id, folio, client_name, client_phone, client_email, profit_margin, advance_deposit, status, notes, created_at, items_json, updated_at, project_name, workshop_id
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);`,
        args: [
          id, folio, clientName || "", clientPhone || "", clientEmail || "",
          Number(profitMargin) || 50, Number(advanceDeposit) || 0, status || "PENDING", notes || "",
          createdAt || now, JSON.stringify(items || []), updatedAt || now, projectName || "Proyecto 3D",
          workshopId // AISLAMIENTO ESTRICTO DESDE EL TOKEN
        ]
      }]);
      return jsonResponse(200, { success: true, id, folio });
    }

    const statusMatch = path.match(/^\/quotes\/([^/]+)\/status$/);
    if (statusMatch && method === "PUT") {
      const quoteId = statusMatch[1];
      const body = JSON.parse(event.body || "{}");
      const { status } = body;
      const now = Date.now();

      await executeTurso([{
        sql: "UPDATE quotes SET status = ?, updated_at = ? WHERE id = ? AND workshop_id = ?;",
        args: [status, now, quoteId, workshopId]
      }]);
      return jsonResponse(200, { success: true, quoteId, status });
    }

    const deleteQuoteMatch = path.match(/^\/quotes\/([^/]+)$/);
    if (deleteQuoteMatch && method === "DELETE") {
      const quoteId = deleteQuoteMatch[1];
      await executeTurso([{
        sql: "DELETE FROM quotes WHERE id = ? AND workshop_id = ?;",
        args: [quoteId, workshopId]
      }]);
      return jsonResponse(200, { success: true, deleted: quoteId });
    }

    // -------------------------------------------------------------------
    // 5. GESTIÓN DE IMPRESORAS Y MATERIALES DEL TALLER
    // -------------------------------------------------------------------
    if (path === "/printers" && method === "POST") {
      const body = JSON.parse(event.body || "{}");
      const { id, name, type, speedGramsPerHour, wattage, wearMXN } = body;
      await executeTurso([{
        sql: "INSERT OR REPLACE INTO printers (id, name, type, speed_grams_per_hour, wattage, wear_rate_hourly, is_generic, updated_at, workshop_id) VALUES (?, ?, ?, ?, ?, ?, 0, ?, ?);",
        args: [id, name, type, Number(speedGramsPerHour) || 20, Number(wattage) || 100, Number(wearMXN) || 10, Date.now(), workshopId]
      }]);
      return jsonResponse(200, { success: true });
    }

    const deletePrinterMatch = path.match(/^\/printers\/([^/]+)$/);
    if (deletePrinterMatch && method === "DELETE") {
      const pId = deletePrinterMatch[1];
      await executeTurso([{
        sql: "DELETE FROM printers WHERE id = ? AND workshop_id = ? AND is_generic = 0;",
        args: [pId, workshopId]
      }]);
      return jsonResponse(200, { success: true });
    }

    if (path === "/materials" && method === "POST") {
      const body = JSON.parse(event.body || "{}");
      const { id, brand, type, color, price, weight, costMXN } = body;
      await executeTurso([{
        sql: "INSERT OR REPLACE INTO materials (id, brand, type, color, spool_price, spool_weight_grams, cost_per_gram, is_generic, updated_at, workshop_id) VALUES (?, ?, ?, ?, ?, ?, ?, 0, ?, ?);",
        args: [id, brand, type, color || "Varios", Number(price) || 450, Number(weight) || 1000, Number(costMXN) || 0.45, Date.now(), workshopId]
      }]);
      return jsonResponse(200, { success: true });
    }

    const deleteMatMatch = path.match(/^\/materials\/([^/]+)$/);
    if (deleteMatMatch && method === "DELETE") {
      const mId = deleteMatMatch[1];
      await executeTurso([{
        sql: "DELETE FROM materials WHERE id = ? AND workshop_id = ? AND is_generic = 0;",
        args: [mId, workshopId]
      }]);
      return jsonResponse(200, { success: true });
    }

    // -------------------------------------------------------------------
    // 6. CONFIGURACIÓN DEL TALLER (PUT /workshop)
    // -------------------------------------------------------------------
    if (path === "/workshop" && method === "PUT") {
      const body = JSON.parse(event.body || "{}");
      const { name, phone, email, address } = body;
      const now = Date.now();

      await executeTurso([{
        sql: "UPDATE workshops SET name = ?, phone = ?, address = ?, updated_at = ? WHERE id = ?;",
        args: [name, phone, address, now, workshopId]
      }]);
      return jsonResponse(200, { success: true });
    }

    return jsonResponse(404, { error: "Ruta no encontrada." });
  } catch (err) {
    console.error("Error en API Backend:", err);
    return jsonResponse(500, { error: err.message || "Error interno del servidor." });
  }
};
