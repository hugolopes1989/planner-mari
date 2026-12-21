package br.mari.planner;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class CalendarioWidget extends AppWidgetProvider {

  static void atualizarTodos(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    for (int id : m.getAppWidgetIds(new ComponentName(c, CalendarioWidget.class))) desenhar(c, m, id);
  }

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) desenhar(c, m, id); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { desenhar(c, m, id); }

  static void desenhar(Context c, AppWidgetManager m, int id) {
    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_cal);
    JSONObject dias = new JSONObject();
    try {
      JSONObject s = new JSONObject(c.getSharedPreferences("mari", Context.MODE_PRIVATE).getString("snap", "{}"));
      Calendar hoje = Calendar.getInstance();
      JSONObject mes = s.optJSONObject("mes");
      if (mes != null && mes.optInt("a") == hoje.get(Calendar.YEAR) && mes.optInt("m") == hoje.get(Calendar.MONTH) + 1)
        dias = mes.optJSONObject("dias") != null ? mes.optJSONObject("dias") : dias;
      JSONArray px = s.optJSONArray("prox");
      if (px != null && px.length() > 0) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < px.length(); k++) b.append(k > 0 ? "\n" : "").append(px.getString(k));
        v.setTextViewText(R.id.prox, b.toString());
      } else if (s.has("mes")) v.setTextViewText(R.id.prox, "Nenhum compromisso nos próximos dias.");
    } catch (Exception ignored) {}

    Bundle op = m.getAppWidgetOptions(id);
    float dens = c.getResources().getDisplayMetrics().density;
    int wdp = Math.max(op.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 180);
    int hdp = Math.max(op.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 260) - 70, 140);
    float esc = Math.min(1.5f, 900f / (wdp * dens));
    int W = (int) (wdp * dens * esc), H = (int) (hdp * dens * esc);
    v.setImageViewBitmap(R.id.cal, calendario(W, H, dias));

    Intent abrir = new Intent(c, MainActivity.class).putExtra("secao", "agenda").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 3, abrir, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    m.updateAppWidget(id, v);
  }

  static int cor(String h, int padrao) { try { return Color.parseColor(h); } catch (Exception e) { return padrao; } }

  static Bitmap calendario(int W, int H, JSONObject dias) {
    Bitmap bm = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    Canvas cv = new Canvas(bm);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Calendar hoje = Calendar.getInstance();
    Calendar ini = (Calendar) hoje.clone(); ini.set(Calendar.DAY_OF_MONTH, 1);
    int primeiro = ini.get(Calendar.DAY_OF_WEEK) - 1, nd = hoje.getActualMaximum(Calendar.DAY_OF_MONTH), dHoje = hoje.get(Calendar.DAY_OF_MONTH);
    int linhas = (primeiro + nd + 6) / 7;

    float topo = H * 0.15f, cab = H * 0.09f;
    String titulo = new SimpleDateFormat("MMMM yyyy", new Locale("pt", "BR")).format(hoje.getTime());
    titulo = titulo.substring(0, 1).toUpperCase() + titulo.substring(1);
    p.setColor(Color.WHITE); p.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD)); p.setTextSize(topo * 0.62f);
    cv.drawText(titulo, 4, topo * 0.72f, p);
    p.setTypeface(Typeface.DEFAULT_BOLD);

    float cw = W / 7f, ch = (H - topo - cab) / linhas;
    String[] sem = {"D", "S", "T", "Q", "Q", "S", "S"};
    p.setTextAlign(Paint.Align.CENTER); p.setTextSize(Math.min(cab * 0.62f, cw * 0.4f)); p.setColor(Color.parseColor("#E5C158"));
    for (int i = 0; i < 7; i++) cv.drawText(sem[i], cw * i + cw / 2, topo + cab * 0.72f, p);

    float tam = Math.min(ch * 0.42f, cw * 0.42f);
    for (int d = 1; d <= nd; d++) {
      int pos = primeiro + d - 1, col = pos % 7, lin = pos / 7;
      float cx = cw * col + cw / 2, cy = topo + cab + ch * lin + ch * 0.45f;
      JSONObject info = dias.optJSONObject(String.valueOf(d));
      if (d == dHoje) {
        p.setColor(Color.parseColor("#E5C158"));
        cv.drawCircle(cx, cy - tam * 0.34f, Math.min(ch, cw) * 0.36f, p);
        p.setColor(Color.parseColor("#0E1D36"));
      } else p.setColor(d < dHoje ? Color.parseColor("#8FA0BF") : Color.WHITE);
      p.setTextSize(tam);
      cv.drawText(String.valueOf(d), cx, cy, p);
      if (info != null) {
        if (info.optBoolean("f")) {
          p.setColor(Color.parseColor("#FF8FA6")); p.setTextSize(tam * 0.55f);
          cv.drawText("♥", cx + cw * 0.3f, cy - tam * 0.55f, p);
        }
        JSONArray cs = info.optJSONArray("c");
        int n = cs == null ? 0 : cs.length();
        float r = Math.max(2.5f, ch * 0.05f), gap = r * 2.6f, x0 = cx - (n - 1) * gap / 2;
        for (int k = 0; k < n; k++) {
          p.setColor(cor(cs.optString(k), Color.parseColor("#E5C158")));
          cv.drawCircle(x0 + k * gap, cy + ch * 0.22f, r, p);
        }
      }
    }
    return bm;
  }
}
