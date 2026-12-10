package com.brewpos.mobile;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int BG=0xff1a1713, INK=0xfff4eee2, MUTED=0xffb5aa98, GREEN=0xff76b8a5, WHITE=0xff26211b, LINE=0xff40372b, PALE=0xff332d24;
    static int dp(Context c,int v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
    static GradientDrawable bg(Context c,int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,radius));return g;}
    static LinearLayout col(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);return l;}
    static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    static void pad(View v,int n){int d=dp(v.getContext(),n);v.setPadding(d,d,d,d);}
    static TextView text(Context c,String s,int sp,int color){TextView t=new TextView(c);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;}
    static TextView bold(Context c,String s,int sp){TextView t=text(c,s,sp,INK);t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    static TextView note(Context c,String s){return text(c,s,13,MUTED);}
    static void gap(LinearLayout l,int n){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),n)));}
    static Button button(Context c,String label,boolean primary,Runnable action){Button b=new Button(c);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(c,7),0,dp(c,7),0);b.setTextColor(primary?BG:INK);b.setBackgroundTintList(ColorStateList.valueOf(primary?GREEN:PALE));b.setOnClickListener(v->action.run());return b;}
    static LinearLayout card(LinearLayout parent){Context c=parent.getContext();LinearLayout l=col(c);l.setBackground(bg(c,WHITE,16));pad(l,14);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(c,10);parent.addView(l,p);return l;}
    static ScrollView scroll(Context c,LinearLayout content){ScrollView s=new ScrollView(c);s.setFillViewport(true);s.addView(content);return s;}
    static void weight(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    static EditText field(LinearLayout l,String hint,int type){EditText e=new EditText(l.getContext());e.setHint(hint);e.setInputType(type);e.setSingleLine(true);e.setTextColor(INK);e.setHintTextColor(MUTED);e.setTextSize(14);e.setBackground(bg(l.getContext(),BG,8));pad(e,10);l.addView(e,new LinearLayout.LayoutParams(-1,-2));return e;}
    static void toast(Context c,String s){Toast.makeText(c,s,Toast.LENGTH_LONG).show();}
    static String error(Exception e){return e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
    static void error(Context c,Exception e){new android.app.AlertDialog.Builder(c).setTitle("Something went wrong").setMessage(error(e)).setPositiveButton("OK",null).show();}
    static void insets(View root){if(android.os.Build.VERSION.SDK_INT<35)return;root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets a=i.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);return i;});if(android.os.Build.VERSION.SDK_INT>=30)root.requestApplyInsets();}
}
