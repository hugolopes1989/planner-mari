package br.mari.planner;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {
  static final String URL = "https://hugolopes1989.github.io/planner-mari/";
  static final String ALIAS = "mari_bio";
  WebView web;
  SharedPreferences prefs;

  @SuppressLint("SetJavaScriptEnabled")
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    prefs = getSharedPreferences("mari", MODE_PRIVATE);
    web = new WebView(this);
    setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    web.addJavascriptInterface(new Ponte(), "MariApp");
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if (u.toString().startsWith(URL) || "jeddrjwzswjuhqwpacsa.supabase.co".equals(u.getHost())) return false;
        startActivity(new Intent(Intent.ACTION_VIEW, u));
        return true;
      }
    });
    if (b != null) web.restoreState(b); else web.loadUrl(URL + secao(getIntent()));
  }

  String secao(Intent i) { String s = i == null ? null : i.getStringExtra("secao"); return s == null ? "" : "#" + s; }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    String s = secao(i);
    if (!s.isEmpty()) web.evaluateJavascript("if(location.hash==='" + s + "'){window.dispatchEvent(new HashChangeEvent('hashchange'))}else{location.hash='" + s + "'}", null);
  }
  @Override public void onRequestPermissionsResult(int req, @NonNull String[] p, @NonNull int[] r) {
    super.onRequestPermissionsResult(req, p, r);
    if (req == 77) {
      js("window.__mariAgenda&&window.__mariAgenda(" + Agenda.permitido(this) + ")");
      PlannerWidget.atualizarTodos(this); CalendarioWidget.atualizarTodos(this);
    }
  }
  @Override protected void onStop() { super.onStop(); if (web != null) web.evaluateJavascript("window.__mariTrancar&&window.__mariTrancar()", null); }
  @Override protected void onResume() { super.onResume(); if (web != null) web.evaluateJavascript("window.__mariVoltou&&window.__mariVoltou()", null); }
  @Override protected void onSaveInstanceState(@NonNull Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }
  @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

  void js(String code) { runOnUiThread(() -> web.evaluateJavascript(code, null)); }
  void bioCb(boolean ok, String dado) { js("window.__mariBio&&window.__mariBio(" + ok + "," + JSONObject.quote(dado == null ? "" : dado) + ")"); }

  SecretKey chave(boolean criar) throws Exception {
    KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
    if (!criar && ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
    KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
    kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256).setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true).build());
    return kg.generateKey();
  }

  void pedirDigital(Cipher c, String titulo, BiometricPrompt.AuthenticationCallback cb) {
    runOnUiThread(() -> {
      BiometricPrompt p = new BiometricPrompt(this, ContextCompat.getMainExecutor(this), cb);
      p.authenticate(new BiometricPrompt.PromptInfo.Builder().setTitle(titulo).setSubtitle("Planner da Mari")
        .setNegativeButtonText("Usar a senha").setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG).build(),
        new BiometricPrompt.CryptoObject(c));
    });
  }

  class Ponte {
    @JavascriptInterface public boolean bioDisponivel() {
      return BiometricManager.from(MainActivity.this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS;
    }
    @JavascriptInterface public boolean bioAtivo() { return prefs.contains("bio_ct"); }
    @JavascriptInterface public void bioRemover() {
      prefs.edit().remove("bio_ct").remove("bio_iv").apply();
      try { KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); ks.deleteEntry(ALIAS); } catch (Exception ignored) {}
    }
    @JavascriptInterface public void bioSalvar(String dekB64) {
      try {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, chave(true));
        pedirDigital(c, "Ativar a digital", new BiometricPrompt.AuthenticationCallback() {
          @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
            try {
              Cipher cc = r.getCryptoObject().getCipher();
              byte[] ct = cc.doFinal(Base64.decode(dekB64, Base64.NO_WRAP));
              prefs.edit().putString("bio_ct", Base64.encodeToString(ct, Base64.NO_WRAP))
                .putString("bio_iv", Base64.encodeToString(cc.getIV(), Base64.NO_WRAP)).apply();
              bioCb(true, "");
            } catch (Exception e) { bioCb(false, "erro"); }
          }
          @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) { bioCb(false, "cancelado"); }
        });
      } catch (Exception e) { bioCb(false, "erro"); }
    }
    @JavascriptInterface public void bioAbrir() {
      try {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, chave(false), new GCMParameterSpec(128, Base64.decode(prefs.getString("bio_iv", ""), Base64.NO_WRAP)));
        pedirDigital(c, "Desbloquear o planner", new BiometricPrompt.AuthenticationCallback() {
          @Override public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult r) {
            try {
              byte[] dek = r.getCryptoObject().getCipher().doFinal(Base64.decode(prefs.getString("bio_ct", ""), Base64.NO_WRAP));
              bioCb(true, Base64.encodeToString(dek, Base64.NO_WRAP));
            } catch (Exception e) { bioCb(false, "erro"); }
          }
          @Override public void onAuthenticationError(int code, @NonNull CharSequence msg) { bioCb(false, "cancelado"); }
        });
      } catch (Exception e) { bioRemover(); bioCb(false, "invalida"); }
    }
    @JavascriptInterface public void widget(String json) {
      prefs.edit().putString("snap", json).apply();
      PlannerWidget.atualizarTodos(MainActivity.this);
      CalendarioWidget.atualizarTodos(MainActivity.this);
      NotasWidget.atualizarTodos(MainActivity.this);
      NotaWidget.atualizarTodos(MainActivity.this);
    }
    @JavascriptInterface public String pendentes() {
      String f = prefs.getString("fila", "[]");
      prefs.edit().putString("fila", "[]").apply();
      return f;
    }
    @JavascriptInterface public boolean agendaPermissao() { return Agenda.permitido(MainActivity.this); }
    @JavascriptInterface public void agendaPedir() {
      runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR}, 77));
    }
    @JavascriptInterface public String agendaListas() { return Agenda.listas(MainActivity.this).toString(); }
    @JavascriptInterface public String agendaEventos(String de, String ate) {
      org.json.JSONArray a = new org.json.JSONArray();
      for (org.json.JSONObject o : Agenda.eventos(MainActivity.this, de, ate)) a.put(o);
      return a.toString();
    }
    @JavascriptInterface public void agendaDesligar(String csv) {
      prefs.edit().putString("gcal_off", csv == null ? "" : csv).apply();
      PlannerWidget.atualizarTodos(MainActivity.this);
      CalendarioWidget.atualizarTodos(MainActivity.this);
    }
    @JavascriptInterface public boolean agendaCriar(String calId, String titulo, String data, String hora) {
      boolean ok = Agenda.criar(MainActivity.this, calId, titulo, data, hora);
      if (ok) { PlannerWidget.atualizarTodos(MainActivity.this); CalendarioWidget.atualizarTodos(MainActivity.this); }
      return ok;
    }
    @JavascriptInterface public void limparWidget() {
      prefs.edit().remove("snap").putString("fila", "[]").apply();
      PlannerWidget.atualizarTodos(MainActivity.this);
      CalendarioWidget.atualizarTodos(MainActivity.this);
      NotasWidget.atualizarTodos(MainActivity.this);
      NotaWidget.atualizarTodos(MainActivity.this);
    }
  }
}
