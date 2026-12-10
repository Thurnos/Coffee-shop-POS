package com.brewpos.mobile;
import org.json.*;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;

public final class RatesFragment extends BaseFragment {
    LinearLayout result;
    @Override void render(){heading("Currency desk","Live reference rates for international customers. Sales remain in EUR.");body.addView(Ui.button(host,"Fetch exchange rates",true,()->host.sync("rates",(ok,e)->{if(!active())return;if(e!=null)problem(e);load(e==null);})));Ui.gap(body,12);result=Ui.col(host);body.addView(result);load(false);}
    void load(boolean fresh){app.run(()->app.db.rate(),(r,e)->{if(!active())return;result.removeAllViews();if(e!=null){problem(e);return;}if(r==null){result.addView(Ui.note(host,"No downloaded rates yet. Tap the button while online."));return;}try{LinearLayout c=Ui.card(result);c.addView(Ui.note(host,fresh?"JUST FETCHED / FRANKFURTER":"SAVED REFERENCE / FRANKFURTER"));JSONObject rates=r.getJSONObject("rates");c.addView(Ui.bold(host,String.format(java.util.Locale.US,"€1 = $%.4f",rates.getDouble("USD")),28));c.addView(Ui.bold(host,String.format(java.util.Locale.US,"€1 = £%.4f",rates.getDouble("GBP")),24));c.addView(Ui.note(host,"Rate date: "+r.getString("date")));c.addView(Ui.note(host,"Downloaded: "+DateFormat.getDateTimeInstance().format(new Date(r.getLong("cachedAt")))));result.addView(Ui.note(host,"Source: api.frankfurter.dev • Reference only, not a payment conversion."));}catch(Exception ex){problem(ex);}});}
}
