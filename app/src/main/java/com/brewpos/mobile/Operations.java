package com.brewpos.mobile;
import org.json.*;
import java.time.*;
import java.util.*;
/** Shared operational rules. Amounts are integer cents until JSON serialization. */
final class Operations {
    static final ZoneId SHOP=ZoneId.of("Europe/Sofia");
    static boolean active(JSONObject o){String s=o.optString("status");return s.equals("NEW")||s.equals("PREPARING")||s.equals("READY");}
    static long created(JSONObject o){if(o.has("createdAt")){try{return Instant.parse(o.getString("createdAt")).toEpochMilli();}catch(Exception ignored){}}return o.optLong("savedAt",0);}
    static String id(JSONObject o,boolean demo){return demo?"D-"+o.optLong("localId"):o.optString("number");}
    static String age(JSONObject o){long t=created(o);if(t<=0)return "Time unavailable";long m=Math.max(0,(System.currentTimeMillis()-t)/60000);return m/60>0?m/60+"h "+m%60+"m":m+" min";}
    static int tableNumber(String raw){String value=raw.trim().replaceFirst("(?i)^table\\s+", "");try{int n=Integer.parseInt(value);return n>=1&&n<=12?n:0;}catch(NumberFormatException e){return 0;}}
    static boolean tableMatches(JSONObject o,int n){return "DINE_IN".equals(o.optString("type"))&&tableNumber(o.optString("tableOrName"))==n;}
    static JSONArray activeOrders(JSONArray a){List<JSONObject> list=new ArrayList<>();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&active(o))list.add(o);}list.sort(Comparator.comparingLong(Operations::created));return new JSONArray(list);}
    static JSONArray lines(JSONObject o,String station){JSONArray a=o.optJSONArray("lines"),out=new JSONArray();if(a!=null)for(int i=0;i<a.length();i++){JSONObject l=a.optJSONObject(i);if(l!=null&&(station.equals("ALL")||station.equals(l.optString("station"))))out.put(l);}return out;}
    static JSONObject assign(JSONObject snapshot,int n)throws JSONException{JSONObject result=new JSONObject(snapshot.toString());JSONObject d=result.getJSONObject("details");d.put("type","DINE_IN").put("table",Integer.toString(n));return result;}
    /** Split unpaid quantities. Percentage adjustments carry over; fixed tips must be removed first. */
    static JSONObject[] split(JSONObject snapshot,int[] take)throws JSONException{
        JSONArray a=snapshot.getJSONArray("cart"),chosen=new JSONArray(),rest=new JSONArray();if(take.length!=a.length())throw new IllegalArgumentException("Basket changed");OrderDetails d=OrderDetails.from(snapshot.getJSONObject("details"));if(d.customCents()!=0)throw new IllegalArgumentException("Remove the custom fixed tip before splitting");
        for(int i=0;i<a.length();i++){JSONObject l=a.getJSONObject(i);int q=l.getInt("quantity"),n=take[i];if(n<0||n>q)throw new IllegalArgumentException("Invalid quantity");if(n>0)chosen.put(new JSONObject(l.toString()).put("quantity",n));if(q-n>0)rest.put(new JSONObject(l.toString()).put("quantity",q-n));}
        if(chosen.length()==0||rest.length()==0)throw new IllegalArgumentException("Select some, but not all, of the items");return new JSONObject[]{new JSONObject().put("cart",chosen).put("details",d.json()),new JSONObject().put("cart",rest).put("details",d.json())};
    }
    static long money(JSONObject o,String k)throws JSONException{return o.isNull(k)?0:Data.cents(o,k);}
    static JSONArray staff(JSONArray sales,LocalDate from,LocalDate to)throws JSONException{
        Map<String,long[]> counts=new TreeMap<>();for(int i=0;i<sales.length();i++){JSONObject o=sales.getJSONObject(i);LocalDate date=Instant.ofEpochMilli(created(o)).atZone(SHOP).toLocalDate();if(date.isBefore(from)||date.isAfter(to)||"VOIDED".equals(o.optString("status")))continue;String name=o.isNull("createdBy")?(o.has("savedAt")?"Demo operator":"Unknown operator"):o.optString("createdBy","Unknown operator");long[] a=counts.computeIfAbsent(name,k->new long[2]);a[0]++;a[1]+=money(o,"total");}JSONArray out=new JSONArray();for(Map.Entry<String,long[]> e:counts.entrySet())out.put(new JSONObject().put("name",e.getKey()).put("orders",e.getValue()[0]).put("revenue",Data.amount(e.getValue()[1])));return out;
    }
    static JSONObject summary(JSONArray sales,LocalDate from,LocalDate to)throws JSONException{
        long revenue=0,cash=0,card=0,discount=0,tips=0;int count=0,voided=0;long[] hours=new long[24];Map<String,Long> sold=new TreeMap<>();
        for(int i=0;i<sales.length();i++){JSONObject o=sales.getJSONObject(i);ZonedDateTime date=Instant.ofEpochMilli(created(o)).atZone(SHOP);if(date.toLocalDate().isBefore(from)||date.toLocalDate().isAfter(to))continue;if("VOIDED".equals(o.optString("status"))){voided++;continue;}count++;long total=money(o,"total");revenue+=total;if("CASH".equals(o.optString("paymentMethod")))cash+=total;else if("CARD".equals(o.optString("paymentMethod")))card+=total;discount+=money(o,"percentDiscount")+money(o,"couponDiscount");tips+=money(o,"tip");hours[date.getHour()]+=total;JSONArray lines=o.optJSONArray("lines");if(lines!=null)for(int j=0;j<lines.length();j++){JSONObject l=lines.getJSONObject(j);sold.merge(l.optString("name"), (long)l.optInt("quantity"),Long::sum);}}
        JSONArray hourly=new JSONArray(),top=new JSONArray();for(long h:hours)hourly.put(Data.amount(h));List<Map.Entry<String,Long>> ranks=new ArrayList<>(sold.entrySet());ranks.sort((a,b)->Long.compare(b.getValue(),a.getValue()));for(int i=0;i<Math.min(5,ranks.size());i++)top.put(new JSONObject().put("name",ranks.get(i).getKey()).put("sold",ranks.get(i).getValue()));
        long avg=count==0?0:java.math.BigDecimal.valueOf(revenue).divide(java.math.BigDecimal.valueOf(count),0,java.math.RoundingMode.HALF_UP).longValueExact();return new JSONObject().put("from",from.toString()).put("to",to.toString()).put("orders",count).put("voided",voided).put("revenue",Data.amount(revenue)).put("cash",Data.amount(cash)).put("card",Data.amount(card)).put("discountsGiven",Data.amount(discount)).put("tips",Data.amount(tips)).put("averageOrder",Data.amount(avg)).put("revenueByHour",hourly).put("bestSellers",top);
    }
}
