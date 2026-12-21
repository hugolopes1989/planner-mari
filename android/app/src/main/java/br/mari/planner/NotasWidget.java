package br.mari.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

public class NotasWidget extends AppWidgetProvider {
  static final int[] IDS = {R.id.nt0, R.id.nt1, R.id.nt2, R.id.nt3, R.id.nt4, R.id.nt5};

  static void atualizarTodos(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, NotasWidget.class))) desenhar(c, m, id);
  }
  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) desenhar(c, m, id); }

  static PendingIntent abrir(Context c, int req, String secao) {
    Intent i = new Intent(c, MainActivity.class).putExtra("secao", secao).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  static void desenhar(Context c, AppWidgetManager m, int wid) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_notas);
    for (int k : IDS) v.setViewVisibility(k, View.INVISIBLE);
    JSONArray cads = null;
    try { cads = new JSONObject(c.getSharedPreferences("mari", Context.MODE_PRIVATE).getString("snap", "{}")).optJSONArray("cad"); } catch (Exception ignored) {}
    if (cads == null || cads.length() == 0) {
      v.setViewVisibility(IDS[0], View.VISIBLE);
      v.setTextViewText(IDS[0], "Abra o planner para ver seus assuntos");
      v.setOnClickPendingIntent(IDS[0], abrir(c, 200, "notas"));
    } else {
      for (int k = 0; k < Math.min(cads.length(), IDS.length); k++) {
        JSONObject o = cads.optJSONObject(k);
        if (o == null) continue;
        String nome = o.optString("nome"), txt = "●  " + nome + "  " + o.optInt("n");
        SpannableString sp = new SpannableString(txt);
        int cor;
        try { cor = Color.parseColor(o.optString("cor")); } catch (Exception e) { cor = Color.parseColor("#E5C158"); }
        sp.setSpan(new ForegroundColorSpan(lighten(cor)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sp.setSpan(new ForegroundColorSpan(Color.parseColor("#B8C4DA")), 3 + nome.length(), txt.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        v.setViewVisibility(IDS[k], View.VISIBLE);
        v.setTextViewText(IDS[k], sp);
        v.setOnClickPendingIntent(IDS[k], abrir(c, 210 + k, "notas-" + o.optString("id")));
      }
    }
    v.setOnClickPendingIntent(R.id.btnNova, abrir(c, 201, "notas-nova"));
    v.setOnClickPendingIntent(R.id.titulo, abrir(c, 202, "notas"));
    m.updateAppWidget(wid, v);
  }

  static int lighten(int c) {
    float[] hsv = new float[3]; Color.colorToHSV(c, hsv);
    hsv[1] = Math.min(hsv[1], 0.6f); hsv[2] = Math.max(hsv[2], 0.85f);
    return Color.HSVToColor(hsv);
  }
}
