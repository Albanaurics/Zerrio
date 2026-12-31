package com.zerrio.app.source

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Lightweight headless WebView JavaScript runtime for executing LNReader v3.0.0 plugin bundles.
 * Uses an OkHttp @JavascriptInterface bridge for CORS-free HTTP requests and provides
 * CommonJS shims for @libs/fetch, @libs/novelStatus, cheerio, htmlparser2, and dayjs.
 */
class LnReaderJsRuntime(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val pendingCalls = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val loadedPlugins = ConcurrentHashMap.newKeySet<String>()
    private val callCounter = AtomicInteger(1)

    @Volatile
    private var webView: WebView? = null
    private var initDeferred: CompletableDeferred<Unit>? = null

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureInitialized() {
        if (initDeferred?.isCompleted == true && webView != null) return
        val deferred = initDeferred ?: CompletableDeferred<Unit>().also { initDeferred = it }
        mainHandler.post {
            if (webView != null) return@post
            val wv = WebView(context.applicationContext)
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.addJavascriptInterface(Bridge(), "ZerrioBridge")
            wv.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!deferred.isCompleted) {
                        deferred.complete(Unit)
                    }
                }
            }
            wv.loadDataWithBaseURL("https://zerrio.local/", BOOTSTRAP_HTML, "text/html", "UTF-8", null)
            webView = wv
        }
        deferred.await()
    }

    suspend fun loadPluginScript(pluginId: String, scriptCode: String) {
        ensureInitialized()
        if (loadedPlugins.contains(pluginId)) return
        val encodedId = jsonQuote(pluginId)
        val encodedCode = jsonQuote(scriptCode)
        val res = evalAsync("window.__zerrioLoadPlugin($encodedId, $encodedCode)")
        if (res.startsWith("ERROR:")) {
            error(res.removePrefix("ERROR:").trim())
        }
        loadedPlugins.add(pluginId)
    }

    fun unloadPlugin(pluginId: String) {
        loadedPlugins.remove(pluginId)
    }

    suspend fun getPluginFiltersJson(pluginId: String, scriptCode: String): String = withContext(Dispatchers.IO) {
        loadPluginScript(pluginId, scriptCode)
        val idQ = jsonQuote(pluginId)
        val res = evalAsync("window.__zerrioGetFilters($idQ)")
        if (res.startsWith("ERROR:")) {
            "{}"
        } else {
            res
        }
    }

    suspend fun callPlugin(
        pluginId: String,
        scriptCode: String,
        method: String,
        argsJson: String
    ): String = withContext(Dispatchers.IO) {
        loadPluginScript(pluginId, scriptCode)
        val idQ = jsonQuote(pluginId)
        val methodQ = jsonQuote(method)
        val res = withTimeout(30_000L) {
            evalAsync("window.__zerrioCall($idQ, $methodQ, $argsJson)")
        }
        if (res.startsWith("ERROR:")) {
            error(res.removePrefix("ERROR:").trim())
        }
        res
    }

    private suspend fun evalAsync(jsExpression: String): String {
        val callId = callCounter.getAndIncrement()
        val deferred = CompletableDeferred<String>()
        pendingCalls[callId] = deferred
        val wrapper = """
            (async function() {
              try {
                const __res = await ($jsExpression);
                window.ZerrioBridge.onResult($callId, typeof __res === 'string' ? __res : JSON.stringify(__res));
              } catch (e) {
                window.ZerrioBridge.onResult($callId, 'ERROR: ' + (e && e.message ? e.message : String(e)));
              }
            })();
        """.trimIndent()
        mainHandler.post {
            webView?.evaluateJavascript(wrapper, null)
        }
        return deferred.await()
    }

    private fun jsonQuote(value: String): String {
        return org.json.JSONObject.quote(value)
    }

    private inner class Bridge {
        @JavascriptInterface
        fun onResult(callId: Int, result: String) {
            pendingCalls.remove(callId)?.complete(result)
        }

        @JavascriptInterface
        fun httpFetch(url: String, method: String, headersJson: String, body: String?): String {
            return runCatching {
                val builder = Request.Builder().url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                    )

                if (headersJson.isNotBlank() && headersJson != "{}") {
                    runCatching {
                        val obj = json.decodeFromString(JsonObject.serializer(), headersJson)
                        obj.forEach { (k, v) ->
                            val hv = v.jsonPrimitive.content
                            if (hv.isNotBlank()) builder.header(k, hv)
                        }
                    }
                }

                val upperMethod = method.uppercase()
                if (upperMethod == "POST" || upperMethod == "PUT" || upperMethod == "PATCH") {
                    val mediaType = "application/x-www-form-urlencoded".toMediaTypeOrNull()
                    val reqBody = (body ?: "").toRequestBody(mediaType)
                    builder.method(upperMethod, reqBody)
                } else {
                    builder.get()
                }

                httpClient.newCall(builder.build()).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    buildJsonObject {
                        put("ok", response.isSuccessful)
                        put("status", response.code)
                        put("url", response.request.url.toString())
                        put("body", text)
                    }.toString()
                }
            }.getOrElse { err ->
                buildJsonObject {
                    put("ok", false)
                    put("status", 0)
                    put("url", url)
                    put("body", "")
                    put("error", err.message ?: "Network error")
                }.toString()
            }
        }
    }

    companion object {
        private val BOOTSTRAP_HTML = """
            <!doctype html><html><head><meta charset="utf-8"></head><body>
            <script>
            (function() {
              const plugins = {};
              const NovelStatus = {
                Unknown: 'Unknown',
                Ongoing: 'Ongoing',
                Completed: 'Completed',
                Licensed: 'Licensed',
                PublishingFinished: 'Publishing Finished',
                Cancelled: 'Cancelled',
                OnHiatus: 'On Hiatus'
              };

              async function fetchApi(url, init) {
                init = init || {};
                const method = (init.method || 'GET').toUpperCase();
                const headers = init.headers || {};
                const body = init.body ? String(init.body) : null;
                const raw = window.ZerrioBridge.httpFetch(String(url), method, JSON.stringify(headers), body);
                const parsed = JSON.parse(raw);
                return {
                  ok: parsed.ok,
                  status: parsed.status,
                  url: parsed.url || url,
                  text: async () => parsed.body || '',
                  json: async () => JSON.parse(parsed.body || '{}')
                };
              }

              async function fetchText(url, init) {
                const res = await fetchApi(url, init);
                return res.text();
              }

              function isUrlAbsolute(url) {
                return /^([a-z][a-z\d+\-.]*:)?\/\//i.test(String(url || ''));
              }

              // Full-featured cheerio shim powered by browser DOMParser (LNReader v3.0.0 compatible)
              function createCheerio(html) {
                const parser = new DOMParser();
                const doc = parser.parseFromString(String(html || ''), 'text/html');
                function toNodes(content) {
                  if (content === null || content === undefined) return [];
                  if (typeof content === 'string') {
                    if (content.indexOf('<') === -1) {
                      return [doc.createTextNode(content)];
                    }
                    const tmp = parser.parseFromString(content, 'text/html');
                    return Array.from(tmp.body.childNodes);
                  }
                  if (content.toArray) return content.toArray();
                  if (content.nodeType) return [content];
                  if (Array.isArray(content)) return content;
                  return [];
                }
                function wrap(els) {
                  const arr = Array.from(els || []).filter(Boolean);
                  const obj = {
                    length: arr.length,
                    toArray: () => arr,
                    get: (i) => i === undefined ? arr : arr[i < 0 ? arr.length + i : i],
                    eq: (i) => {
                      const idx = i < 0 ? arr.length + i : i;
                      return wrap(arr[idx] ? [arr[idx]] : []);
                    },
                    first: () => wrap(arr.length ? [arr[0]] : []),
                    last: () => wrap(arr.length ? [arr[arr.length - 1]] : []),
                    slice: (s, e) => wrap(arr.slice(s, e)),
                    find: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        if (el && el.querySelectorAll) {
                          try { out.push(...el.querySelectorAll(sel)); } catch (_) {}
                        }
                      }
                      return wrap(out);
                    },
                    addBack: (sel) => {
                      if (!sel) return obj;
                      return wrap(arr);
                    },
                    contents: () => {
                      const out = [];
                      for (const el of arr) {
                        if (el && el.childNodes) {
                          for (const ch of el.childNodes) out.push(ch);
                        }
                      }
                      return wrap(out);
                    },
                    filter: (pred) => {
                      if (typeof pred === 'function') {
                        return wrap(arr.filter((el, i) => pred.call(el, i, el)));
                      }
                      if (typeof pred === 'string') {
                        return wrap(arr.filter(el => el && el.matches && (() => { try { return el.matches(pred); } catch (_) { return false; } })()));
                      }
                      return obj;
                    },
                    not: (pred) => {
                      if (typeof pred === 'function') {
                        return wrap(arr.filter((el, i) => !pred.call(el, i, el)));
                      }
                      if (typeof pred === 'string') {
                        return wrap(arr.filter(el => !(el && el.matches && (() => { try { return el.matches(pred); } catch (_) { return false; } })())));
                      }
                      return obj;
                    },
                    is: (sel) => {
                      if (typeof sel !== 'string') return false;
                      return arr.some(el => el && el.matches && (() => { try { return el.matches(sel); } catch (_) { return false; } })());
                    },
                    children: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        for (const ch of (el.children || [])) {
                          if (!sel || (() => { try { return ch.matches(sel); } catch (_) { return false; } })()) out.push(ch);
                        }
                      }
                      return wrap(out);
                    },
                    parent: () => wrap(arr.map(e => e.parentElement).filter(Boolean)),
                    parents: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        let p = el.parentElement;
                        while (p) {
                          if (!sel || (() => { try { return p.matches(sel); } catch (_) { return false; } })()) out.push(p);
                          p = p.parentElement;
                        }
                      }
                      return wrap(out);
                    },
                    closest: (sel) => wrap(arr.map(e => e.closest ? e.closest(sel) : null).filter(Boolean)),
                    next: () => wrap(arr.map(e => e.nextElementSibling).filter(Boolean)),
                    nextAll: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        let n = el.nextElementSibling;
                        while (n) {
                          if (!sel || (() => { try { return n.matches(sel); } catch (_) { return false; } })()) out.push(n);
                          n = n.nextElementSibling;
                        }
                      }
                      return wrap(out);
                    },
                    prev: () => wrap(arr.map(e => e.previousElementSibling).filter(Boolean)),
                    prevAll: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        let n = el.previousElementSibling;
                        while (n) {
                          if (!sel || (() => { try { return n.matches(sel); } catch (_) { return false; } })()) out.push(n);
                          n = n.previousElementSibling;
                        }
                      }
                      return wrap(out);
                    },
                    siblings: (sel) => {
                      const out = [];
                      for (const el of arr) {
                        const parent = el.parentElement;
                        if (!parent) continue;
                        for (const ch of parent.children) {
                          if (ch !== el && (!sel || (() => { try { return ch.matches(sel); } catch (_) { return false; } })())) out.push(ch);
                        }
                      }
                      return wrap(out);
                    },
                    text: (val) => {
                      if (val !== undefined) {
                        arr.forEach(e => { if (e) e.textContent = String(val); });
                        return obj;
                      }
                      return arr.map(e => e.textContent || '').join('');
                    },
                    html: (val) => {
                      if (val !== undefined) {
                        arr.forEach(e => { if (e && 'innerHTML' in e) e.innerHTML = String(val); });
                        return obj;
                      }
                      return arr.length && arr[0].innerHTML !== undefined ? arr[0].innerHTML : '';
                    },
                    attr: (name, val) => {
                      if (val !== undefined) {
                        arr.forEach(e => { if (e && e.setAttribute) e.setAttribute(name, String(val)); });
                        return obj;
                      }
                      if (!arr.length || !arr[0].getAttribute) return undefined;
                      const v = arr[0].getAttribute(name);
                      return v === null ? undefined : v;
                    },
                    prop: (name, val) => obj.attr(name, val),
                    data: (name, val) => obj.attr('data-' + name, val),
                    removeAttr: (name) => {
                      arr.forEach(e => { if (e && e.removeAttribute) e.removeAttribute(name); });
                      return obj;
                    },
                    val: (v) => {
                      if (v !== undefined) { arr.forEach(e => { if (e) e.value = v; }); return obj; }
                      return arr.length ? arr[0].value : undefined;
                    },
                    before: (content) => {
                      arr.forEach((e, idx) => {
                        if (!e || !e.parentNode) return;
                        const nodes = toNodes(content);
                        for (const n of nodes) {
                          e.parentNode.insertBefore(idx === 0 ? n : n.cloneNode(true), e);
                        }
                      });
                      return obj;
                    },
                    after: (content) => {
                      arr.forEach((e, idx) => {
                        if (!e || !e.parentNode) return;
                        const nodes = toNodes(content);
                        const ref = e.nextSibling;
                        for (const n of nodes) {
                          e.parentNode.insertBefore(idx === 0 ? n : n.cloneNode(true), ref);
                        }
                      });
                      return obj;
                    },
                    append: (content) => {
                      arr.forEach((e, idx) => {
                        if (!e || !e.appendChild) return;
                        const nodes = toNodes(content);
                        for (const n of nodes) {
                          e.appendChild(idx === 0 ? n : n.cloneNode(true));
                        }
                      });
                      return obj;
                    },
                    prepend: (content) => {
                      arr.forEach((e, idx) => {
                        if (!e || !e.insertBefore) return;
                        const nodes = toNodes(content);
                        const ref = e.firstChild;
                        for (const n of nodes) {
                          e.insertBefore(idx === 0 ? n : n.cloneNode(true), ref);
                        }
                      });
                      return obj;
                    },
                    empty: () => {
                      arr.forEach(e => { if (e && 'innerHTML' in e) e.innerHTML = ''; });
                      return obj;
                    },
                    clone: () => wrap(arr.map(e => e.cloneNode ? e.cloneNode(true) : e)),
                    replaceWith: (content) => {
                      arr.forEach(e => {
                        if (!e || !e.parentNode) return;
                        const nodes = toNodes(content);
                        if (!nodes.length) {
                          e.parentNode.removeChild(e);
                          return;
                        }
                        const frag = doc.createDocumentFragment();
                        for (const n of nodes) frag.appendChild(n);
                        e.parentNode.replaceChild(frag, e);
                      });
                      return obj;
                    },
                    remove: () => { arr.forEach(e => e && e.remove && e.remove()); return obj; },
                    each: (cb) => {
                      for (let i = 0; i < arr.length; i++) {
                        if (cb.call(arr[i], i, arr[i]) === false) break;
                      }
                      return obj;
                    },
                    map: (cb) => {
                      const mapped = arr.map((el, i) => cb.call(el, i, el)).filter(x => x !== null && x !== undefined);
                      return { get: () => mapped, toArray: () => mapped };
                    },
                    hasClass: (c) => arr.some(e => e.classList && e.classList.contains(c)),
                    addClass: (c) => { arr.forEach(e => e.classList && e.classList.add(...String(c).split(/\s+/).filter(Boolean))); return obj; },
                    removeClass: (c) => { arr.forEach(e => e.classList && e.classList.remove(...String(c).split(/\s+/).filter(Boolean))); return obj; }
                  };
                  return obj;
                }
                const $ = function(selector, ctx) {
                  if (!selector) return wrap([]);
                  if (typeof selector === 'string') {
                    if (selector.trim().startsWith('<')) {
                      const tmp = parser.parseFromString(selector, 'text/html');
                      return wrap(tmp.body.children);
                    }
                    const root = ctx ? (ctx.querySelectorAll ? ctx : doc) : doc;
                    try { return wrap(root.querySelectorAll(selector)); } catch (_) { return wrap([]); }
                  }
                  if (selector.nodeType) return wrap([selector]);
                  if (selector.toArray) return selector;
                  return wrap([]);
                };
                $.html = (el) => {
                  if (!el) return doc.body ? doc.body.innerHTML : doc.documentElement.outerHTML;
                  if (el.outerHTML) return el.outerHTML;
                  return wrap(el).html();
                };
                $.root = () => wrap([doc.body]);
                return $;
              }

              // htmlparser2 SAX Parser shim powered by DOMParser (with LNReader v3.0.0 extensions)
              const VOID_ELEMENTS = new Set([
                'area','base','br','col','embed','hr','img','input','link','meta','param','source','track','wbr'
              ]);
              class HtmlParser {
                constructor(handlers) {
                  this.handlers = handlers || {};
                  this.buffer = '';
                  this._paused = false;
                }
                isVoidElement(tag) {
                  return VOID_ELEMENTS.has(String(tag || '').toLowerCase());
                }
                pause() { this._paused = true; }
                resume() { this._paused = false; }
                reset() { this.buffer = ''; this._paused = false; }
                write(chunk) { this.buffer += String(chunk || ''); }
                end(chunk) {
                  if (chunk !== undefined) this.buffer += String(chunk || '');
                  const doc = new DOMParser().parseFromString(this.buffer, 'text/html');
                  const h = this.handlers;
                  const walk = (node) => {
                    if (this._paused) return;
                    if (node.nodeType === 1) {
                      const tag = node.tagName.toLowerCase();
                      const attribs = {};
                      if (node.attributes) {
                        for (const a of node.attributes) attribs[a.name] = a.value;
                      }
                      if (h.onopentag) h.onopentag(tag, attribs);
                      if (this._paused) return;
                      for (const child of node.childNodes) {
                        walk(child);
                        if (this._paused) return;
                      }
                      if (h.onclosetag && !this._paused) h.onclosetag(tag);
                    } else if (node.nodeType === 3) {
                      if (h.ontext && node.nodeValue && !this._paused) h.ontext(node.nodeValue);
                    }
                  };
                  if (doc.body) walk(doc.body);
                  if (h.onend) h.onend();
                }
              }

              const PluginError = {
                NetworkError: 'NETWORK_ERROR',
                Captcha: 'CAPTCHA',
                InvalidResponse: 'INVALID_RESPONSE',
                NotFound: 'NOT_FOUND',
                Unknown: 'UNKNOWN'
              };

              function createPluginError(code, opts) {
                opts = opts || {};
                const err = new Error(opts.message || String(code || 'PluginError'));
                err.code = code || PluginError.Unknown;
                err.status = opts.status;
                err.url = opts.url;
                return err;
              }

              function httpError(status, message, url) {
                return createPluginError(PluginError.NetworkError, {
                  status,
                  message: message || ('HTTP ' + status),
                  url
                });
              }

              function checkResponse(res, opts) {
                if (res && (res.ok || (opts && opts.search && res.status === 404))) return res;
                if (res && res.status === 404 && opts && opts.notFoundCode) {
                  throw createPluginError(opts.notFoundCode, { status: 404, message: opts.message, url: res.url });
                }
                throw httpError(res ? res.status : 0, opts && opts.message, res && res.url);
              }

              function isChallengeHtml(html) {
                const s = String(html || '');
                return /cf-browser-verification|challenges\.cloudflare\.com|just a moment\.\.\./i.test(s);
              }

              function assertNoChallenge(html, reqUrl, finalUrl, message) {
                if (isChallengeHtml(html)) {
                  throw createPluginError(PluginError.Captcha, {
                    status: 403,
                    message: message || 'Site returned a Cloudflare/CAPTCHA challenge.',
                    url: finalUrl || reqUrl
                  });
                }
              }

              const storageMap = {};
              const storageShim = {
                get: (k) => storageMap[k],
                set: (k, v) => { storageMap[k] = v; },
                delete: (k) => { delete storageMap[k]; },
                getAllKeys: () => Object.keys(storageMap),
                clearAll: () => { for (const k of Object.keys(storageMap)) delete storageMap[k]; }
              };

              function customRequire(id) {
                switch (id) {
                  case '@libs/fetch':
                    return { fetchApi, fetchText, fetchProto: fetchApi, fetchFile: fetchApi };
                  case '@libs/novelStatus':
                    return { NovelStatus };
                  case '@libs/pluginError':
                    return {
                      PluginError,
                      createPluginError,
                      httpError,
                      checkResponse,
                      isChallengeHtml,
                      assertNoChallenge,
                      isPluginError: (e) => !!(e && typeof e.code === 'string')
                    };
                  case '@libs/storage':
                    return { storage: storageShim, localStorage: storageShim, sessionStorage: storageShim };
                  case '@libs/defaultCover':
                    return { defaultCover: '' };
                  case '@libs/isAbsoluteUrl':
                    return { isUrlAbsolute };
                  case '@libs/filterInputs':
                    return { FilterTypes: { Picker: 'Picker', TextInput: 'Text', Switch: 'Switch', CheckboxGroup: 'Checkbox', ExcludableCheckboxGroup: 'XCheckbox' } };
                  case 'cheerio':
                    return { load: createCheerio, default: { load: createCheerio } };
                  case 'htmlparser2':
                    return { Parser: HtmlParser };
                  case 'dayjs':
                    return function(d) {
                      const dt = d ? new Date(d) : new Date();
                      const api = {
                        format: () => dt.toISOString(),
                        toISOString: () => dt.toISOString(),
                        toDate: () => dt,
                        valueOf: () => dt.getTime(),
                        unix: () => Math.floor(dt.getTime() / 1000),
                        isValid: () => !isNaN(dt.getTime()),
                        add: () => api,
                        subtract: () => api
                      };
                      return api;
                    };
                  default:
                    return {};
                }
              }

              window.__zerrioLoadPlugin = function(pluginId, code) {
                const module = { exports: {} };
                const exports = module.exports;
                const fn = new Function('require', 'module', 'exports', 'fetch', code);
                fn(customRequire, module, exports, fetchApi);
                const instance = module.exports.default || module.exports;
                if (!instance) throw new Error('Plugin exported nothing: ' + pluginId);
                plugins[pluginId] = instance;
                return 'OK';
              };

              window.__zerrioGetFilters = function(pluginId) {
                const plugin = plugins[pluginId];
                if (!plugin || !plugin.filters) return '{}';
                return JSON.stringify(plugin.filters);
              };

              window.__zerrioCall = async function(pluginId, method, args) {
                const plugin = plugins[pluginId];
                if (!plugin) throw new Error('Plugin not loaded: ' + pluginId);
                if (typeof plugin[method] !== 'function') {
                  throw new Error('Plugin missing method: ' + method);
                }
                const callArgs = Array.isArray(args) ? args.slice() : [];
                if (method === 'popularNovels') {
                  const defaultFilters = {};
                  if (plugin.filters && typeof plugin.filters === 'object') {
                    for (const key of Object.keys(plugin.filters)) {
                      const def = plugin.filters[key];
                      if (def && typeof def === 'object') {
                        defaultFilters[key] = {
                          type: def.type,
                          value: def.value !== undefined && def.value !== null ? def.value : ''
                        };
                      }
                    }
                  }
                  const opts = callArgs[1] && typeof callArgs[1] === 'object' ? callArgs[1] : {};
                  if (opts.showLatestNovels === undefined) opts.showLatestNovels = false;
                  if (!opts.filters || typeof opts.filters !== 'object') {
                    opts.filters = defaultFilters;
                  } else {
                    const merged = Object.assign({}, defaultFilters);
                    for (const k of Object.keys(opts.filters)) {
                      const val = opts.filters[k];
                      const type = (defaultFilters[k] && defaultFilters[k].type) || 'Picker';
                      merged[k] = (val && typeof val === 'object' && 'value' in val)
                        ? val
                        : { type, value: val };
                    }
                    opts.filters = merged;
                  }
                  callArgs[1] = opts;
                }
                const result = await plugin[method].apply(plugin, callArgs);
                return JSON.stringify(result === undefined ? null : result);
              };
            })();
            </script>
            </body></html>
        """.trimIndent()
    }
}
