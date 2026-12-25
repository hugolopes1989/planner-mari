package br.mari.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** Mostra uma nota inteira na tela inicial. Cada widget guarda qual nota mostra; a seta abre a lista para trocar. */
public class NotaWidget extends AppWidgetProvider {

  static void atualizarTodos(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, NotaWidget.class))) desenhar(c, m, id);
  }
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) desenhar(c, m, id); }
  @Override public void onDeleted(Context c, int[] ids) {
    SharedPreferences.Editor e = c.getSharedPreferences("mari", Context.MODE_PRIVATE).edit();
    for (int id : ids) e.remove("nota_w_" + id);
    e.apply();
  }

  static JSONArray notas(Context c) {
    try { JSONArray a = new JSONObject(c.getSharedPreferences("mari", Context.MODE_PRIVATE).getString("snap", "{}")).optJSONArray("notasW"); return a == null ? new JSONArray() : a; }
    catch (Exception e) { return new JSONArray(); }
  }

  static void desenhar(Context c, AppWidgetManager m, int wid) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_nota);
    SharedPreferences p = c.getSharedPreferences("mari", Context.MODE_PRIVATE);
    String escolhida = p.getString("nota_w_" + wid, "");
    JSONArray ns = notas(c);
    JSONObject n = null;
    for (int i = 0; i < ns.length(); i++) { JSONObject o = ns.optJSONObject(i); if (o != null && o.optString("id").equals(escolhida)) { n = o; break; } }
    if (n == null && escolhida.isEmpty() && ns.length() > 0) n = ns.optJSONObject(0);
    String secao = "notas";
    if (n != null) {
      v.setTextViewText(R.id.ntTit, n.optString("tit"));
      String txt = n.optString("txt");
      v.setTextViewText(R.id.ntTxt, txt.isEmpty() ? "Nota vazia. Toque para escrever." : txt);
      secao = "nota-" + n.optString("id");
    } else if (ns.length() == 0) {
      v.setTextViewText(R.id.ntTit, "Nota");
      v.setTextViewText(R.id.ntTxt, "Abra o planner para carregar suas notas.");
    } else {
      v.setTextViewText(R.id.ntTit, "Nota");
      v.setTextViewText(R.id.ntTxt, "Esta nota foi apagada. Toque na seta para escolher outra.");
    }
    Intent abrir = new Intent(c, MainActivity.class).putExtra("secao", secao).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      .setData(Uri.parse("mari://nota/" + wid));
    v.setOnClickPendingIntent(R.id.ntTxt, PendingIntent.getActivity(c, 1000 + wid, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    v.setOnClickPendingIntent(R.id.ntTit, PendingIntent.getActivity(c, 1000 + wid, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    Intent esc = new Intent(c, NotaEscolha.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid)
      .setData(Uri.parse("mari://escolher/" + wid)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    v.setOnClickPendingIntent(R.id.ntSeta, PendingIntent.getActivity(c, 5000 + wid, esc, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    m.updateAppWidget(wid, v);
  }
}
