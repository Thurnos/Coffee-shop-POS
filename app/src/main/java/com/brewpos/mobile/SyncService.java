package com.brewpos.mobile;

import android.app.Service;
import android.content.Intent;
import android.os.*;

/** Started only from visible UI. Executes a finite refresh on a worker, not on the service's main thread. */
public final class SyncService extends Service {
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null){stopSelf(startId);return START_NOT_STICKY;}
        final ResultReceiver receiver=intent.getParcelableExtra("receiver");final String action=intent.getStringExtra("task");
        BrewApp app=(BrewApp)getApplication();
        app.run(()->{if("rates".equals(action)){app.db.rate(Api.publicRate());}else if("menu".equals(action)){if(app.api==null)throw new IllegalStateException("Connect to the server first");app.db.putCatalog(app.scope,app.api.menu());}else throw new IllegalArgumentException("Unknown sync task");return true;},(ok,error)->{Bundle b=new Bundle();if(error!=null)b.putString("error",error.getMessage());if(receiver!=null)receiver.send(error==null?1:0,b);stopSelf(startId);});
        return START_NOT_STICKY;
    }
}
