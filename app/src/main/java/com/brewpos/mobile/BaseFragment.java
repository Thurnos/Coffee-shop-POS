package com.brewpos.mobile;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.Fragment;

abstract class BaseFragment extends Fragment {
    MainActivity host; BrewApp app; LinearLayout body;
    @Override public View onCreateView(LayoutInflater inflater,ViewGroup container,Bundle state){host=(MainActivity)requireActivity();app=host.app;body=Ui.col(host);Ui.pad(body,14);ScrollView view=Ui.scroll(host,body);render();return view;}
    abstract void render();
    boolean active(){return isAdded()&&body!=null&&!host.isDestroyed();}
    @Override public void onDestroyView(){body=null;super.onDestroyView();}
    void heading(String title,String subtitle){body.removeAllViews();body.addView(Ui.bold(host,title,24));body.addView(Ui.note(host,subtitle));Ui.gap(body,14);}
    void problem(Exception error){if(active())Ui.error(host,error);}
}
