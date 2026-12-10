package com.brewpos.mobile;
import android.content.*;
import android.os.*;
import android.widget.*;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import org.json.*;
public final class MainActivity extends FragmentActivity {
    static final int HOST=0x10002001;
    BrewApp app; JSONArray cart=new JSONArray(); OrderDetails details=new OrderDetails(); String tab="menu"; TextView subtitle; boolean busy=false,loaded=false;
    final ActivityResultLauncher<Intent> checkout=registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),r->{if(r.getResultCode()==RESULT_OK){cart=new JSONArray();details=new OrderDetails();persist();show("menu");}else if(r.getResultCode()==RESULT_FIRST_USER&&r.getData()!=null){try{cart=new JSONArray(r.getData().getStringExtra("cart"));}catch(Exception ignored){}persist();updateHeader();}});
    @Override public void onCreate(Bundle state){super.onCreate(state);app=(BrewApp)getApplication();
        LinearLayout root=Ui.col(this);root.setBackgroundColor(Ui.BG);setContentView(root);Ui.insets(root);
        LinearLayout header=Ui.row(this);Ui.pad(header,8);LinearLayout title=Ui.col(this);title.addView(Ui.bold(this,"BREW  /  COUNTER",22));subtitle=Ui.note(this,"");title.addView(subtitle);Ui.weight(header,title);
        android.widget.HorizontalScrollView navigation=new android.widget.HorizontalScrollView(this);navigation.setHorizontalScrollBarEnabled(false);LinearLayout nav=Ui.row(this);for(String[] n:new String[][]{{"menu","POS"},{"kitchen","Kitchen"},{"tables","Tables"},{"dashboard","Dashboard"},{"orders","Orders"},{"rates","Rates"},{"settings","Setup"}})nav.addView(Ui.button(this,n[1],false,()->show(n[0])));navigation.addView(nav);header.addView(navigation,new LinearLayout.LayoutParams(0,-2,3));root.addView(header);
        FrameLayout host=new FrameLayout(this);host.setId(HOST);root.addView(host,new LinearLayout.LayoutParams(-1,0,1));
        if(state!=null&&app.scope.equals(state.getString("scope"))){try{cart=new JSONArray(state.getString("cart","[]"));details=OrderDetails.from(new JSONObject(state.getString("details","{}")));tab=state.getString("tab","menu");loaded=true;}catch(Exception ignored){}}
        if(loaded){show(tab);return;}setBusy(true);final String scope=app.scope;app.run(()->app.db.draft(scope),(saved,e)->{if(isDestroyed())return;if(e==null&&scope.equals(app.scope)){JSONArray a=saved.optJSONArray("cart");if(a!=null)cart=a;details=OrderDetails.from(saved.optJSONObject("details"));}loaded=true;setBusy(false);show("menu");});
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putString("cart",cart.toString());out.putString("details",details.json().toString());out.putString("scope",app.scope);out.putString("tab",tab);super.onSaveInstanceState(out);}
    void show(String name){if(busy||!loaded||getSupportFragmentManager().isStateSaved())return;tab=name;Fragment f;switch(name){case "kitchen":f=new KitchenFragment();break;case "tables":f=new TablesFragment();break;case "dashboard":f=new DashboardFragment();break;case "orders":f=new OrdersFragment();break;case "rates":f=new RatesFragment();break;case "settings":f=new SettingsFragment();break;default:f=new MenuFragment();}getSupportFragmentManager().beginTransaction().replace(HOST,f).commit();updateHeader();}
    void updateHeader(){subtitle.setText((busy?"WORKING  •  ":"")+(app.demo()?"OFFLINE DEMO  /  SQLite":"CONNECTED  /  "+app.staff));Fragment f=getSupportFragmentManager().findFragmentById(HOST);if(f instanceof MenuFragment)((MenuFragment)f).refreshOrder();}
    void setBusy(boolean b){busy=b;updateHeader();}
    JSONObject snapshot() throws JSONException{return new JSONObject().put("cart",Data.copy(cart)).put("details",details.json());}
    void applyDraft(JSONObject o){cart=o.optJSONArray("cart");if(cart==null)cart=new JSONArray();details=OrderDetails.from(o.optJSONObject("details"));}
    void persist(){if(!loaded)return;try{String scope=app.scope;JSONObject snapshot=snapshot();app.run(()->{app.db.draft(scope,snapshot);return true;},(ok,e)->{if(e!=null&&!isDestroyed())Ui.toast(this,"Draft could not be saved: "+Ui.error(e));});}catch(Exception e){Ui.error(this,e);}}
    void changed(){persist();updateHeader();}
    void reset(){cart=new JSONArray();details=new OrderDetails();changed();}
    void add(JSONObject line) throws JSONException {if(busy||!app.canSell())return;for(int i=0;i<cart.length();i++){JSONObject l=cart.getJSONObject(i);if(l.getLong("menuItemId")==line.getLong("menuItemId")&&String.valueOf(l.opt("size")).equals(String.valueOf(line.opt("size")))&&l.getLong("unitCents")==line.getLong("unitCents")&&String.valueOf(l.opt("optionIds")).equals(String.valueOf(line.opt("optionIds")))&&l.optString("specialRequest").equals(line.optString("specialRequest"))){int q=l.getInt("quantity")+line.getInt("quantity");if(q>50)throw new IllegalArgumentException("Maximum 50 per line");l.put("quantity",q);changed();return;}}if(cart.length()>=60)throw new IllegalArgumentException("Maximum 60 basket lines");cart.put(line);changed();}
    void change(int i,int delta){if(busy)return;try{JSONObject l=cart.getJSONObject(i);int q=l.getInt("quantity")+delta;if(q<=0)cart.remove(i);else if(q<=50)l.put("quantity",q);changed();}catch(Exception e){Ui.error(this,e);}}
    void openCheckout(String payment){if(busy||cart.length()==0||!app.canSell())return;try{details.validate();details.due(cart);persist();checkout.launch(new Intent(this,CheckoutActivity.class).putExtra("cart",cart.toString()).putExtra("details",details.json().toString()).putExtra("payment",payment).putExtra("scope",app.scope));}catch(Exception e){Ui.error(this,e);}}
    void sync(String task,BrewApp.Done<Boolean> done){if(busy)return;setBusy(true);ResultReceiver receiver=new ResultReceiver(new Handler(Looper.getMainLooper())){@Override protected void onReceiveResult(int code,Bundle b){if(isDestroyed())return;setBusy(false);done.accept(code==1,code==1?null:new IllegalStateException(b.getString("error","Sync failed")));}};try{startService(new Intent(this,SyncService.class).putExtra("task",task).putExtra("receiver",receiver));}catch(Exception e){setBusy(false);done.accept(false,e);}}
}
