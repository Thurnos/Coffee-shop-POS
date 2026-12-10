package com.brewpos.mobile;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.Fragment;
import org.json.*;
import java.util.*;
public final class MenuFragment extends Fragment {
    MainActivity host; BrewApp app; JSONArray menu=new JSONArray(); LinearLayout products,chips; OrderPanel panel; String category="All",query=""; int columns=4;
    @Override public View onCreateView(LayoutInflater inflater,ViewGroup container,Bundle state){host=(MainActivity)requireActivity();app=host.app;LinearLayout root=Ui.row(host);root.setGravity(Gravity.TOP);Ui.pad(root,8);
        LinearLayout left=Ui.col(host);root.addView(left,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout tools=Ui.row(host);EditText search=Ui.field(tools,"Search menu…",android.text.InputType.TYPE_CLASS_TEXT);search.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();draw();}public void afterTextChanged(Editable e){}});if(!app.demo())tools.addView(Ui.button(host,"Sync",false,()->host.sync("menu",(ok,e)->{if(!isAdded()||products==null)return;if(e!=null)Ui.error(host,e);load();})));left.addView(tools);
        HorizontalScrollView h=new HorizontalScrollView(host);h.setHorizontalScrollBarEnabled(false);chips=Ui.row(host);h.addView(chips);left.addView(h);drawChips();
        products=Ui.col(host);ScrollView scroll=Ui.scroll(host,products);left.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));left.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int width=(r-l)/Math.max(1,Ui.dp(host,1));int next=Math.max(2,Math.min(5,width/112));if(next!=columns){columns=next;draw();}});
        panel=new OrderPanel(host);int screen=getResources().getConfiguration().screenWidthDp;int w=Math.max(245,Math.min(370,(int)(screen*.32)));LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(Ui.dp(host,w),-1);pp.leftMargin=Ui.dp(host,10);root.addView(panel,pp);load();return root;
    }
    void load(){String scope=app.scope;app.run(()->{app.db.seed(app);return app.db.catalog(scope);},(a,e)->{if(!isAdded()||products==null||!scope.equals(app.scope))return;if(e!=null){Ui.error(host,e);return;}menu=a;drawChips();draw();});}
    void drawChips(){if(chips==null)return;chips.removeAllViews();LinkedHashSet<String> cats=new LinkedHashSet<>(Arrays.asList("All","Coffee","Tea","Bakery","Food","Cold","Specialty"));for(int i=0;i<menu.length();i++)cats.add(menu.optJSONObject(i).optString("category"));for(String c:cats){Button b=Ui.button(host,c,c.equals(category),()->{category=c;drawChips();draw();});chips.addView(b);}}
    void draw(){if(products==null)return;products.removeAllViews();LinearLayout row=null;int n=0;for(int i=0;i<menu.length();i++){JSONObject p=menu.optJSONObject(i);String name=p.optString("name");if(!category.equals("All")&&!category.equals(p.optString("category")))continue;if(!name.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))continue;if(n%columns==0){row=Ui.row(host);row.setGravity(Gravity.TOP);products.addView(row);}LinearLayout tile=Ui.col(host);tile.setGravity(Gravity.CENTER);Ui.pad(tile,6);tile.setBackground(Ui.bg(host,Ui.WHITE,12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,Ui.dp(host,116),1);lp.setMargins(Ui.dp(host,3),Ui.dp(host,3),Ui.dp(host,3),Ui.dp(host,3));row.addView(tile,lp);TextView emoji=Ui.text(host,p.optString("emoji","☕"),27,Ui.INK);tile.addView(emoji);TextView label=Ui.bold(host,name,14);label.setGravity(Gravity.CENTER);label.setMaxLines(2);tile.addView(label);try{tile.addView(Ui.note(host,Data.money(Data.cents(p,"basePrice"))));}catch(Exception ignored){}boolean available=p.optBoolean("available",true)&&(p.isNull("stockQuantity")||p.optInt("stockQuantity",1)>0);tile.setAlpha(available?1f:.45f);tile.setContentDescription(name+(available?", customize":", sold out"));tile.setFocusable(available);if(available)tile.setOnClickListener(v->{if(!host.busy&&app.canSell())ModifierDialog.open(host,p);});n++;}if(row!=null&&n%columns!=0)for(int j=n%columns;j<columns;j++)row.addView(new View(host),new LinearLayout.LayoutParams(0,1,1));if(n==0)products.addView(Ui.note(host,"No matching products"));}
    void refreshOrder(){if(panel!=null)panel.refresh();}
    @Override public void onDestroyView(){panel=null;products=null;chips=null;super.onDestroyView();}
}
