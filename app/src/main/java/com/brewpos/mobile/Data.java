package com.brewpos.mobile;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.io.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Data extends SQLiteOpenHelper {
    static final String DEMO="demo";
    Data(Context c){super(c,"brewpos.db",null,3);}
    @Override public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE draft (scope TEXT PRIMARY KEY, payload TEXT NOT NULL)");
        d.execSQL("CREATE TABLE catalog (scope TEXT PRIMARY KEY, payload TEXT NOT NULL, updated INTEGER NOT NULL)");
        d.execSQL("CREATE TABLE sales (id INTEGER PRIMARY KEY AUTOINCREMENT, scope TEXT NOT NULL, remote_id TEXT, payload TEXT NOT NULL, created INTEGER NOT NULL)");
        d.execSQL("CREATE UNIQUE INDEX remote_sale ON sales(scope,remote_id)");
        createTables(d);
        d.execSQL("CREATE TABLE rates (id INTEGER PRIMARY KEY CHECK(id=1), payload TEXT NOT NULL, updated INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase d,int old,int version){if(old<2){d.execSQL("CREATE TABLE IF NOT EXISTS draft (scope TEXT PRIMARY KEY, payload TEXT NOT NULL)");d.delete("catalog","scope=?",new String[]{DEMO});}if(old<3)createTables(d);}
    private void createTables(SQLiteDatabase d){
        d.execSQL("CREATE TABLE IF NOT EXISTS table_state (scope TEXT NOT NULL, table_no INTEGER NOT NULL, seated INTEGER NOT NULL DEFAULT 0, held TEXT, PRIMARY KEY(scope,table_no))");
    }
    JSONObject tables(String scope)throws JSONException{JSONObject result=new JSONObject();try(Cursor c=getReadableDatabase().rawQuery("SELECT table_no,seated,held FROM table_state WHERE scope=?",new String[]{scope})){while(c.moveToNext()){JSONObject t=new JSONObject().put("seated",c.getInt(1)!=0);if(!c.isNull(2))t.put("held",new JSONObject(c.getString(2)));result.put(c.getString(0),t);}}return result;}
    private JSONObject table(String scope,int n)throws JSONException{JSONObject t=tables(scope).optJSONObject(Integer.toString(n));return t==null?new JSONObject():t;}
    private void writeTable(String scope,int n,boolean seated,JSONObject held){if(n<1||n>12)throw new IllegalArgumentException("Invalid table");ContentValues v=new ContentValues();v.put("scope",scope);v.put("table_no",n);v.put("seated",seated?1:0);if(held==null)v.putNull("held");else v.put("held",held.toString());if(getWritableDatabase().insertWithOnConflict("table_state",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Table state could not be saved");}
    void seat(String scope,int n,boolean seated)throws JSONException{SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{JSONObject t=table(scope,n);JSONObject held=t.optJSONObject("held");if(!seated&&held!=null)throw new IllegalStateException("Resume or transfer the unpaid order first");writeTable(scope,n,seated,held);db.setTransactionSuccessful();}finally{db.endTransaction();}}
    void park(String scope,int n,JSONObject snapshot)throws JSONException{SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{if(table(scope,n).optJSONObject("held")!=null)throw new IllegalStateException("This table already has an unpaid order");writeTable(scope,n,true,Operations.assign(snapshot,n));draft(scope,new JSONObject());db.setTransactionSuccessful();}finally{db.endTransaction();}}
    JSONObject resumeTable(String scope,int n,int[] split)throws JSONException{SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{JSONObject t=table(scope,n),held=t.optJSONObject("held");if(held==null)throw new IllegalStateException("No unpaid order at this table");JSONObject active=draft(scope);if(active.optJSONArray("cart")!=null&&active.getJSONArray("cart").length()>0)throw new IllegalStateException("Park or finish the current basket first");JSONObject result;if(split==null){result=held;writeTable(scope,n,true,null);}else{JSONObject[] parts=Operations.split(held,split);result=parts[0];writeTable(scope,n,true,parts[1]);}draft(scope,result);db.setTransactionSuccessful();return result;}finally{db.endTransaction();}}
    void transfer(String scope,int from,int to)throws JSONException{if(from==to)throw new IllegalArgumentException("Choose a different table");SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{JSONObject source=table(scope,from),target=table(scope,to);JSONObject held=source.optJSONObject("held");if(held==null||target.optJSONObject("held")!=null||target.optBoolean("seated"))throw new IllegalStateException("Source or destination is no longer available");writeTable(scope,to,true,Operations.assign(held,to));writeTable(scope,from,false,null);db.setTransactionSuccessful();}finally{db.endTransaction();}}
    void draft(String scope,JSONObject payload){ContentValues v=new ContentValues();v.put("scope",scope);v.put("payload",payload.toString());if(getWritableDatabase().insertWithOnConflict("draft",null,v,SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException("Draft could not be saved");}
    JSONObject draft(String scope)throws JSONException{try(Cursor c=getReadableDatabase().rawQuery("SELECT payload FROM draft WHERE scope=?",new String[]{scope})){return c.moveToFirst()?new JSONObject(c.getString(0)):new JSONObject();}}
    JSONObject customer(String phone)throws JSONException{String digits=phone.replaceAll("\\D", "");JSONArray all=sales(DEMO);int visits=0;long spent=0;String name="";for(int i=0;i<all.length();i++){JSONObject o=all.getJSONObject(i);if(digits.equals(o.optString("customerPhone"))){visits++;spent+=cents(o,o.has("total")?"total":"toPay");if(name.isEmpty())name=o.optString("customerName");}}return new JSONObject().put("name",name).put("visits",visits).put("totalSpent",amount(spent));}
    static String read(InputStream in) throws IOException {try(InputStream s=in; ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] a=new byte[4096]; int n; while((n=s.read(a))!=-1){b.write(a,0,n);} return new String(b.toByteArray(),StandardCharsets.UTF_8);}}
    void seed(Context c) throws Exception {if(!hasCatalog(DEMO)) putCatalog(DEMO,new JSONArray(read(c.getAssets().open("menu.json"))));}
    boolean hasCatalog(String scope){try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM catalog WHERE scope=?",new String[]{scope})){return c.moveToFirst();}}
    void putCatalog(String scope,JSONArray a){ContentValues v=new ContentValues();v.put("scope",scope);v.put("payload",a.toString());v.put("updated",System.currentTimeMillis());getWritableDatabase().insertWithOnConflict("catalog",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
    JSONArray catalog(String scope) throws JSONException {try(Cursor c=getReadableDatabase().rawQuery("SELECT payload FROM catalog WHERE scope=?",new String[]{scope})){return c.moveToFirst()?new JSONArray(c.getString(0)):new JSONArray();}}
    void rate(JSONObject r){ContentValues v=new ContentValues();v.put("id",1);v.put("payload",r.toString());v.put("updated",System.currentTimeMillis());getWritableDatabase().insertWithOnConflict("rates",null,v,SQLiteDatabase.CONFLICT_REPLACE);}
    JSONObject rate() throws JSONException {try(Cursor c=getReadableDatabase().rawQuery("SELECT payload,updated FROM rates WHERE id=1",null)){if(!c.moveToFirst())return null;return new JSONObject(c.getString(0)).put("cachedAt",c.getLong(1));}}
    long save(String scope,String remote,JSONObject payload){ContentValues v=new ContentValues();v.put("scope",scope);v.put("remote_id",remote);v.put("payload",payload.toString());v.put("created",System.currentTimeMillis());return getWritableDatabase().insertOrThrow("sales",null,v);}
    long saveAndClear(String scope,String remote,JSONObject payload){SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{long id=save(scope,remote,payload);if("DINE_IN".equals(payload.optString("type"))){int n=Operations.tableNumber(payload.optString("tableOrName"));if(n>0){try{JSONObject t=table(scope,n);writeTable(scope,n,true,t.optJSONObject("held"));}catch(JSONException e){throw new IllegalStateException("Invalid table data",e);}}}d.delete("draft","scope=?",new String[]{scope});d.setTransactionSuccessful();return id;}finally{d.endTransaction();}}
    JSONArray sales(String scope) throws JSONException {JSONArray a=new JSONArray();try(Cursor c=getReadableDatabase().rawQuery("SELECT id,remote_id,payload,created FROM sales WHERE scope=? ORDER BY id DESC",new String[]{scope})){while(c.moveToNext())a.put(new JSONObject(c.getString(2)).put("localId",c.getLong(0)).put("remoteId",c.isNull(1)?JSONObject.NULL:c.getString(1)).put("savedAt",c.getLong(3)));}return a;}
    void advanceDemo(long id) throws JSONException {advanceDemo(id,null);}
    void advanceDemo(long id,String expected) throws JSONException {SQLiteDatabase d=getWritableDatabase();d.beginTransaction();try{JSONObject o;try(Cursor c=d.rawQuery("SELECT payload FROM sales WHERE scope='demo' AND id=?",new String[]{Long.toString(id)})){if(!c.moveToFirst())throw new IllegalArgumentException("Order not found");o=new JSONObject(c.getString(0));}if(expected!=null&&!expected.equals(o.getString("status")))throw new IllegalStateException("Order changed; refresh the queue");o.put("status",next(o.getString("status")));ContentValues v=new ContentValues();v.put("payload",o.toString());d.update("sales",v,"scope='demo' AND id=?",new String[]{Long.toString(id)});d.setTransactionSuccessful();}finally{d.endTransaction();}}
    static String next(String s){switch(s){case "NEW":return "PREPARING";case "PREPARING":return "READY";case "READY":return "DONE";default:throw new IllegalStateException("Order already closed");}}
    static long cents(JSONObject o,String key) throws JSONException {return new BigDecimal(o.getString(key)).movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact();}
    static BigDecimal amount(long cents){return BigDecimal.valueOf(cents,2);}
    static String money(long cents){return "€"+amount(cents).toPlainString();}
    static long total(JSONArray a) throws JSONException {long t=0;for(int i=0;i<a.length();i++){JSONObject l=a.getJSONObject(i);t+=l.getLong("unitCents")*l.getInt("quantity");}return t;}
    static JSONObject line(JSONObject p,String size,int qty) throws JSONException {long price=cents(p,"basePrice");if(p.optBoolean("sizeable")){if("SMALL".equals(size))price-=40;if("LARGE".equals(size))price+=60;}return new JSONObject().put("menuItemId",p.getLong("id")).put("name",p.getString("name")).put("size",p.optBoolean("sizeable")?size:JSONObject.NULL).put("quantity",qty).put("unitCents",price);}
    static JSONArray copy(JSONArray a){try{return new JSONArray(a.toString());}catch(JSONException e){throw new IllegalArgumentException(e);}}
    static JSONObject configuredLine(JSONObject p,String size,int qty,JSONArray options,String note)throws JSONException {
        JSONObject l=line(p,size,qty);long price=l.getLong("unitCents");JSONArray ids=new JSONArray(), names=new JSONArray();
        for(int i=0;i<options.length();i++){JSONObject o=options.getJSONObject(i);ids.put(o.getLong("id"));names.put(o.getString("name"));price+=cents(o,"price");}
        return l.put("unitCents",price).put("optionIds",ids).put("extras",names).put("specialRequest",note).put("station",p.optString("station"));
    }
    static String description(JSONObject l){StringBuilder b=new StringBuilder();if(!l.isNull("size"))b.append(l.optString("size"));JSONArray a=l.optJSONArray("extras");if(a!=null)for(int i=0;i<a.length();i++){if(b.length()>0)b.append(" · ");b.append(a.optString(i));}String note=l.optString("specialRequest","");if(!note.isEmpty()&&!note.equals("null")){if(b.length()>0)b.append(" · ");b.append(note);}return b.toString();}
    static JSONObject demoOrder(JSONArray cart,OrderDetails d,String payment,long cash) throws JSONException {
        JSONArray lines=new JSONArray();for(int i=0;i<cart.length();i++){JSONObject l=cart.getJSONObject(i);lines.put(new JSONObject(l.toString()).put("sizeCode",l.isNull("size")?"":l.getString("size").substring(0,1)).put("lineTotal",amount(l.getLong("unitCents")*l.getInt("quantity"))));}
        long sub=total(cart),discount=SaleMath.discount(sub,d.discount),tip=SaleMath.tip(sub,d.discount,d.tip,d.customCents()),due=d.due(cart);
        return new JSONObject().put("lines",lines).put("type",d.type).put("tableOrName",d.table).put("note",d.note).put("status","NEW").put("subtotal",amount(sub)).put("percentDiscount",amount(discount)).put("discountPercent",d.discount).put("total",amount(sub-discount)).put("tip",amount(tip)).put("toPay",amount(due)).put("paymentMethod",payment).put("changeGiven",amount("CASH".equals(payment)?cash-due:0)).put("customerPhone",d.phone.replaceAll("\\D", "")).put("customerName",d.name).put("printReceipt",d.receipt).put("printTickets",d.tickets);
    }
}
