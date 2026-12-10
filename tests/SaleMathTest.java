package com.brewpos.mobile;
public final class SaleMathTest {
    static void eq(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        eq(SaleMath.due(380+60+50+80,0,0,0),570);
        eq(SaleMath.due(1140,10,5,0),1077);
        eq(SaleMath.due(1140,20,15,200),1112);
        eq(SaleMath.discount(105,10),11);
        eq(SaleMath.parse("2,50"),250);
        eq(SaleMath.parse(""),0);
        try{SaleMath.parse("-1");throw new AssertionError("negative accepted");}catch(IllegalArgumentException expected){}
        try{SaleMath.parse("1.001");throw new AssertionError("fraction of cent accepted");}catch(ArithmeticException expected){}
        System.out.println("8 pricing assertions passed");
    }
}
