package com.brewpos.mobile;
import org.json.*;
final class OrderDetails {
    String type="DINE_IN",table="",note="",phone="",name="",custom="";
    int discount=0,tip=0; boolean tickets=true,receipt=true;
    long customCents(){return SaleMath.parse(custom);}
    long due(JSONArray cart)throws JSONException{return SaleMath.due(Data.total(cart),discount,tip,customCents());}
    JSONObject json(){try{return new JSONObject().put("type",type).put("table",table).put("note",note).put("phone",phone).put("name",name).put("custom",custom).put("discount",discount).put("tip",tip).put("tickets",tickets).put("receipt",receipt);}catch(JSONException e){throw new IllegalStateException(e);}}
    static OrderDetails from(JSONObject o){OrderDetails d=new OrderDetails();if(o==null)return d;d.type=o.optString("type","DINE_IN");d.table=o.optString("table");d.note=o.optString("note");d.phone=o.optString("phone");d.name=o.optString("name");d.custom=o.optString("custom");d.discount=o.optInt("discount");d.tip=o.optInt("tip");d.tickets=o.optBoolean("tickets",true);d.receipt=o.optBoolean("receipt",true);return d;}
    void validate(){customCents();if(!phone.trim().isEmpty()&&phone.replaceAll("\\D","").length()<4)throw new IllegalArgumentException("Enter at least 4 phone digits");}
}
