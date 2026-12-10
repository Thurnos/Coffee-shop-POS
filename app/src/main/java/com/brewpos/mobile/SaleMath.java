package com.brewpos.mobile;
import java.math.*;
/** Pure integer-cent calculation, mirrors server PricingCalculator. */
final class SaleMath {
    static long percent(long cents,int percent){return BigDecimal.valueOf(cents).multiply(BigDecimal.valueOf(percent)).divide(BigDecimal.valueOf(100),0,RoundingMode.HALF_UP).longValueExact();}
    static long discount(long subtotal,int percent){return percent(subtotal,percent);}
    static long tip(long subtotal,int discount,int tip,long custom){return custom>0?custom:percent(subtotal-discount(subtotal,discount),tip);}
    static long due(long subtotal,int discount,int tip,long custom){return subtotal-discount(subtotal,discount)+tip(subtotal,discount,tip,custom);}
    static long parse(String text){if(text.trim().isEmpty())return 0;long value=new BigDecimal(text.trim().replace(',','.')).movePointRight(2).longValueExact();if(value<0||value>100000000)throw new IllegalArgumentException("Amount out of range");return value;}
}
