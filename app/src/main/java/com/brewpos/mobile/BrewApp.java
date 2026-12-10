package com.brewpos.mobile;

import android.app.Application;
import android.os.*;
import org.json.*;
import java.util.concurrent.*;

public final class BrewApp extends Application {
    Data db; final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"brewpos-worker"));
    final Handler main=new Handler(Looper.getMainLooper());
    volatile Api api; volatile String scope=Data.DEMO, role="OWNER", staff="Demo operator";
    @Override public void onCreate(){super.onCreate();db=new Data(this);}
    interface Job<T>{T run() throws Exception;} interface Done<T>{void accept(T result,Exception error);}
    <T> void run(Job<T> job,Done<T> done){worker.execute(()->{T value=null;Exception error=null;try{value=job.run();}catch(Exception e){error=e;}T v=value;Exception ex=error;main.post(()->done.accept(v,ex));});}
    boolean demo(){return Data.DEMO.equals(scope);}
    boolean canSell(){return demo()||!"BARISTA".equals(role);}
    void connect(String base,String user,String pass,String newPass) throws Exception {
        Api next=new Api(base);JSONObject me=next.login(user,pass);
        if(me.optBoolean("mustChangePassword")){if(newPass.length()<8){try{next.logout();}catch(Exception ignored){}throw new IllegalArgumentException("First login requires a new password (at least 8 characters). Fill the optional new password field.");}me=next.post("/api/auth/change-password",new JSONObject().put("currentPassword",pass).put("newPassword",newPass));}
        String nextScope=next.base+"|"+me.getString("username");JSONArray catalog=next.menu();db.putCatalog(nextScope,catalog);
        if(api!=null){try{api.logout();}catch(Exception ignored){}}
        api=next;role=me.getString("role");staff=me.optString("displayName",user);scope=nextScope;
    }
    void disconnect(){if(api!=null){try{api.logout();}catch(Exception ignored){}}api=null;role="OWNER";staff="Demo operator";scope=Data.DEMO;}
}
