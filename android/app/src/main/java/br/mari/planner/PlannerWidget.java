package br.mari.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class PlannerWidget extends AppWidgetProvider {
  static final String AGUA = "br.mari.planner.AGUA";

  static String hoje() { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()); }

  static void atualizarTodos(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    int[] ids = m.getAppWidgetIds(new ComponentName(c, PlannerWidget.class));
    for (int id : ids) desenhar(c, m, id);
  }

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) desenhar(c, m, id); }

  @Override public void onReceive(Context c, Intent i) {
    super.onReceive(c, i);
    if (!AGUA.equals(i.getAction())) return;
    SharedPreferences p = c.getSharedPreferences("mari", Context.MODE_PRIVATE);
    try {
      JSONObject s = new JSONObject(p.getString("snap", "{}"));
      if (!hoje().equals(s.optString("d"))) { s = new JSONObject(); s.put("d", hoje()); }
      int a = Math.min(8, s.optInt("agua", 0) + 1);
      s.put("agua", a);
      JSONArray f = new JSONArray(p.getString("fila", "[]"));
      f.put(new JSONObject().put("t", "agua").put("d", hoje()).put("v", a));
      p.edit().putString("snap", s.toString()).putString("fila", f.toString()).apply();
    } catch (Exception ignored) {}
    atualizarTodos(c);
  }

  static void desenhar(Context c, AppWidgetManager m, int id) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_dia);
    SharedPreferences p = c.getSharedPreferences("mari", Context.MODE_PRIVATE);
    v.setTextViewText(R.id.data, new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR")).format(new Date()));
    try {
      JSONObject s = new JSONObject(p.getString("snap", "{}"));
      boolean doDia = hoje().equals(s.optString("d"));
      v.setTextViewText(R.id.titulo, s.optString("ola", "Planner da Mari"));
      v.setTextViewText(R.id.frase, s.optString("frase", ""));
      StringBuilder b = new StringBuilder();
      if (!doDia || !s.has("prio")) b.append("Abra o planner para carregar o seu dia.");
      else {
        JSONArray pr = s.optJSONArray("prio");
        for (int k = 0; pr != null && k < pr.length(); k++) {
          JSONObject o = pr.getJSONObject(k);
          if (o.optString("t").isEmpty()) continue;
          b.append(o.optBoolean("ok") ? "✓ " : "○ ").append(o.optString("t")).append('\n');
        }
        JSONArray ev = s.optJSONArray("ev");
        for (int k = 0; ev != null && k < Math.min(ev.length(), 3); k++) b.append("• ").append(ev.getString(k)).append('\n');
        if (b.length() == 0) b.append("Dia livre. Que tal escolher suas 3 prioridades?");
      }
      v.setTextViewText(R.id.corpo, b.toString().trim());
      v.setTextViewText(R.id.agua, "Água: " + (doDia ? s.optInt("agua", 0) : 0) + " de 8 copos");
    } catch (Exception ignored) {}
    Intent abrir = new Intent(c, MainActivity.class).putExtra("secao", "hoje").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 1, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    Intent agua = new Intent(c, PlannerWidget.class).setAction(AGUA);
    v.setOnClickPendingIntent(R.id.btnAgua, PendingIntent.getBroadcast(c, 2, agua, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    m.updateAppWidget(id, v);
  }
}
