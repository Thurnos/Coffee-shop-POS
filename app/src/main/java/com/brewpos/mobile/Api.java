package com.brewpos.mobile;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One in-memory session; only used on BrewApp's single worker. Never persists passwords or cookies. */
final class Api {
    final String base; final CookieManager cookies=new CookieManager(null,CookiePolicy.ACCEPT_ORIGINAL_SERVER);
    Api(String base) throws Exception {URI u=new URI(base.trim());if(!("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))||u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!(u.getPath().isEmpty()||u.getPath().equals("/")))throw new IllegalArgumentException("Use a server root URL such as http://10.0.2.2:8080");this.base=base.trim().replaceAll("/+$","");}
    static final class HttpError extends IOException {final int status;HttpError(int s,String m){super("HTTP "+s+": "+m);status=s;}}
    String request(String path,String method,String body,String contentType) throws Exception {
        URI uri=URI.create(base+path);HttpURLConnection c=(HttpURLConnection)uri.toURL().openConnection();
        try{c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestMethod(method);c.setRequestProperty("Accept","application/json");
            for(Map.Entry<String,List<String>> h:cookies.get(uri,Collections.emptyMap()).entrySet())c.setRequestProperty(h.getKey(),String.join("; ",h.getValue()));
            if(!method.equals("GET"))for(HttpCookie cookie:cookies.getCookieStore().get(uri))if(cookie.getName().equals("XSRF-TOKEN"))c.setRequestProperty("X-XSRF-TOKEN",cookie.getValue());
            if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type",contentType);byte[] bytes=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}}
            int status=c.getResponseCode();cookies.put(uri,c.getHeaderFields());InputStream in=status>=400?c.getErrorStream():c.getInputStream();String text=in==null?"":Data.read(in);
            if(status<200||status>=300){String msg=text;try{msg=new JSONObject(text).optString("message",text);}catch(JSONException ignored){}throw new HttpError(status,msg.length()>250?msg.substring(0,250):msg);}
            return text;
        }finally{c.disconnect();}
    }
    JSONObject login(String user,String pass) throws Exception {String form="username="+URLEncoder.encode(user,"UTF-8")+"&password="+URLEncoder.encode(pass,"UTF-8");JSONObject me=new JSONObject(request("/api/auth/login","POST",form,"application/x-www-form-urlencoded"));request("/api/auth/me","GET",null,null);return me;}
    JSONObject post(String path,JSONObject body) throws Exception {return new JSONObject(request(path,"POST",body.toString(),"application/json"));}
    JSONArray menu() throws Exception {JSONArray menu=new JSONArray(request("/api/menu","GET",null,null)), groups=new JSONArray(request("/api/menu/option-groups","GET",null,null));Map<String,JSONArray> map=new HashMap<>();for(int i=0;i<groups.length();i++){JSONObject g=groups.getJSONObject(i);map.put(g.getString("code"),g.getJSONArray("options"));}for(int i=0;i<menu.length();i++){JSONObject p=menu.getJSONObject(i);JSONArray a=map.get(p.optString("optionGroupCode"));p.put("options",a==null?new JSONArray():a);}return menu;}
    JSONObject customer(String phone)throws Exception{return new JSONObject(request("/api/customers/"+phone.replaceAll("\\D",""),"GET",null,null));}
    JSONArray queue() throws Exception {return new JSONArray(request("/api/orders/queue","GET",null,null));}
    JSONObject report(String from,String to)throws Exception{return new JSONObject(request("/api/reports/summary?from="+from+"&to="+to,"GET",null,null));}
    JSONArray reportOrders(String from,String to)throws Exception{return new JSONArray(request("/api/reports/orders?from="+from+"&to="+to,"GET",null,null));}
    JSONObject currentShift()throws Exception{String r=request("/api/shifts/current","GET",null,null);return r.trim().isEmpty()?null:new JSONObject(r);}
    void advance(String id,String expected)throws Exception{JSONObject order=new JSONObject(request("/api/orders/"+id,"GET",null,null));if(!expected.equals(order.getString("status")))throw new IllegalStateException("Order changed; refresh the queue");post("/api/orders/"+id+"/advance",new JSONObject());}
    void logout() throws Exception {try{request("/api/auth/logout","POST",null,null);}finally{cookies.getCookieStore().removeAll();}}
    JSONObject order(JSONArray cart,OrderDetails d,String payment,long cash) throws Exception {
        JSONArray lines=new JSONArray();for(int i=0;i<cart.length();i++){JSONObject l=cart.getJSONObject(i);lines.put(new JSONObject().put("menuItemId",l.getLong("menuItemId")).put("size",l.opt("size")).put("quantity",l.getInt("quantity")).put("optionIds",l.optJSONArray("optionIds")==null?new JSONArray():l.optJSONArray("optionIds")).put("specialRequest",l.optString("specialRequest","")));}
        return post("/api/orders",new JSONObject().put("type",d.type).put("tableOrName",d.table).put("note",d.note).put("lines",lines).put("discountPercent",d.discount).put("tipPercent",d.tip).put("tipAmount",Data.amount(d.customCents())).put("customerPhone",d.phone).put("customerName",d.name).put("paymentMethod",payment).put("cashReceived","CASH".equals(payment)?Data.amount(cash):JSONObject.NULL).put("printReceipt",d.receipt).put("printTickets",d.tickets));
    }
    static JSONObject publicRate() throws Exception {Api a=new Api("https://api.frankfurter.dev");JSONObject r=new JSONObject(a.request("/v1/latest?base=EUR&symbols=USD,GBP","GET",null,null));if(!"EUR".equals(r.getString("base")))throw new IOException("Unexpected currency base");r.getJSONObject("rates").getDouble("USD");r.getJSONObject("rates").getDouble("GBP");r.getString("date");return r;}
}
