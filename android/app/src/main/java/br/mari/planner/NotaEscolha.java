package br.mari.planner;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Lista de notas para escolher qual aparece num widget de nota. */
public class NotaEscolha extends AppCompatActivity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    int wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
    setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
    if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
    setTitle("Qual nota mostrar?");

    JSONArray ns = NotaWidget.notas(this);
    List<String> nomes = new ArrayList<>(), ids = new ArrayList<>();
    for (int i = 0; i < ns.length(); i++) {
      JSONObject o = ns.optJSONObject(i);
      if (o == null) continue;
      ids.add(o.optString("id"));
      nomes.add(o.optString("tit") + (o.optString("cad").isEmpty() ? "" : "  ·  " + o.optString("cad")));
    }
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    int pad = (int) (16 * getResources().getDisplayMetrics().density);
    box.setPadding(pad, pad / 2, pad, pad);
    if (ids.isEmpty()) {
      TextView t = new TextView(this);
      t.setText("Abra o Planner da Mari, entre e crie suas notas. Depois toque na seta do widget de novo.");
      t.setTextSize(16);
      box.addView(t);
    } else {
      ListView lv = new ListView(this);
      lv.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, nomes));
      lv.setOnItemClickListener((parent, view, pos, id) -> {
        getSharedPreferences("mari", MODE_PRIVATE).edit().putString("nota_w_" + wid, ids.get(pos)).apply();
        NotaWidget.desenhar(this, AppWidgetManager.getInstance(this), wid);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        finish();
      });
      box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (int) (420 * getResources().getDisplayMetrics().density)));
    }
    setContentView(box);
  }
}
