package com.mishkat.livethemes;
import android.content.Context;
import android.graphics.*;
import java.util.*;

/** Offline approximate Egyptian Survey calculation; civil timezone Africa/Cairo. */
final class PrayerRenderer {
 static final String[] CITIES={"القاهرة","شبين الكوم","الإسكندرية","المنصورة","أسيوط","أسوان"};
 static final double[] LAT={30.0444,30.5586,31.2001,31.04,27.18,24.09}, LON={31.2357,31.01,29.9187,31.38,31.18,32.90};
 static final String[] METHODS={"الهيئة المصرية العامة للمساحة","رابطة العالم الإسلامي","أم القرى","أمريكا الشمالية ISNA","كراتشي"};
 static final String[] N={"الفجر","الشروق","الظهر","العصر","المغرب","العشاء"};
 static final String[] ICON={"☀","☀","◷","☀","◐","☾"};
 static double rad(double a){return Math.toRadians(a);}
 static double angle(double lat,double dec,double alt){return Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,(Math.sin(rad(alt))-Math.sin(lat)*Math.sin(dec))/(Math.cos(lat)*Math.cos(dec))))))*4;}
 static long[] times(Calendar day,double lat,double lon,int method,boolean ramadan){
  double g=2*Math.PI/365*(day.get(Calendar.DAY_OF_YEAR)-1);
  double eq=229.18*(.000075+.001868*Math.cos(g)-.032077*Math.sin(g)-.014615*Math.cos(2*g)-.040849*Math.sin(2*g));
  double d=.006918-.399912*Math.cos(g)+.070257*Math.sin(g)-.006758*Math.cos(2*g)+.000907*Math.sin(2*g)-.002697*Math.cos(3*g)+.00148*Math.sin(3*g);
  double l=rad(lat), noon=720-4*lon-eq+day.getTimeZone().getOffset(day.getTimeInMillis())/60000.0;
  double asr=Math.toDegrees(Math.atan(1/(1+Math.tan(Math.abs(l-d)))));
  double[] fa={19.5,18,18.5,15,18}, ia={17.5,17,0,15,18};
  double[] m={noon-angle(l,d,-fa[method]),noon-angle(l,d,-.833),noon,noon+angle(l,d,asr),noon+angle(l,d,-.833),method==2?noon+angle(l,d,-.833)+(ramadan?120:90):noon+angle(l,d,-ia[method])};
  Calendar start=(Calendar)day.clone();start.set(Calendar.HOUR_OF_DAY,0);start.set(Calendar.MINUTE,0);start.set(Calendar.SECOND,0);start.set(Calendar.MILLISECOND,0);
  long[] out=new long[6];for(int i=0;i<6;i++)out[i]=start.getTimeInMillis()+Math.round(m[i])*60000;return out;
 }
 static String time(long t, TimeZone zone){java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("h:mm",Locale.US);f.setTimeZone(zone);Calendar c=Calendar.getInstance(f.getTimeZone());c.setTimeInMillis(t);return f.format(new Date(t))+(c.get(Calendar.HOUR_OF_DAY)<12?" ص":" م");}
 static boolean dark(int c){int r=(c>>16)&255,g=(c>>8)&255,b=c&255;return r*299+g*587+b*114<110000;}
 static void rect(Canvas c,Paint p,float x,float y,float w,float h,int color){p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,15,15,p);}
 static void txt(Canvas c,Paint p,String s,float x,float y,float size,int color){p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);p.setShadowLayer(1.5f,0,1, dark(color)?0x00000000:0xcc000000);c.drawText(s,x,y,p);p.clearShadowLayer();}
 static void draw(Context ctx,Canvas c,int w,int h,ClockRenderer.Style st,Calendar ignored,int level,boolean charging){
  int city=Math.max(0,Math.min(st.city,CITIES.length-1)); boolean gps=st.gps; double lat=gps?st.lat:LAT[city], lon=gps?st.lon:LON[city]; int method=Math.max(0,Math.min(st.method,METHODS.length-1)); String place=gps?"موقعي":CITIES[city]; TimeZone zone=gps?TimeZone.getDefault():TimeZone.getTimeZone("Africa/Cairo"); Calendar now=Calendar.getInstance(zone);long ms=now.getTimeInMillis();long[] t6=times(now,lat,lon,method,st.ramadan);int next=0;long target=0;for(int i=0;i<6;i++){if(i!=1&&t6[i]>ms){next=i;target=t6[i];break;}}boolean tomorrow=target==0;if(tomorrow){now.add(Calendar.DATE,1);target=times(now,lat,lon,method,st.ramadan)[0];}
  long sec=Math.max(0,(target-ms+999)/1000);String countdown=String.format(Locale.US,"%02d:%02d:%02d",sec/3600,sec/60%60,sec%60);
  // same seven themes as the home-screen prayer widget
  int t=Math.max(0,Math.min(st.prayerColor,PrayerWidget.THEME_NAMES.length-1));
  int[] col=PrayerWidget.COLORS[t]; boolean light=PrayerWidget.LIGHT[t], none=t==6;
  float op=Math.max(0,Math.min(100,st.prayerOpacity))/100f;
  int[] TOP={0x1A3A7A,0x137A5A,0x262626,0xFFFCF2,0xFFFFFF,0x000000,0}, BOT={0x081433,0x03261B,0x000000,0xE9DCB9,0xF3F5FA,0x000000,0};
  float[] MAXA={.95f,.95f,.95f,1f,1f,.45f,0};
  int[] RIM={0xB3D9B15C,0xB3D9B15C,0xB3D9B15C,0xB3C9A04E,0x991A3FD0,0x66FFFFFF,0};
  int a=Math.round(255*MAXA[t]*op);
  int top0=TOP[t]|(a<<24), bot0=BOT[t]|(a<<24);
  int rimC=none?0:(RIM[t]&0xffffff)|(Math.round(((RIM[t]>>>24)&255)*Math.max(.35f,op))<<24);
  int tile=light?0x14000000:none||t==5?0x59000000:0x33000000;
  int box=none?0x59000000:bot0;   // small boxes (battery, dates, verse)
  int gold=col[0], fg=col[1], cd=col[2], muted=col[3], navy=0xff142653;
  float panelH=326, batteryH=st.prayerBattery?34:0, dateH=(st.prayerGregorian||st.prayerHijri)?(st.prayerGregorian&&st.prayerHijri?54:32):0;
  Typeface vtf=ClockRenderer.font(ctx);
  float verseBoxH=st.verse?ClockRenderer.verseBoxHeight(w,vtf):0;
  float bottom=h*.885f-(st.verse?verseBoxH+w*.03f:0);
  float total=panelH+batteryH+dateH+12;
  float scale=Math.min(w/360f*Math.max(.6f,Math.min(1f,st.prayerScale/100f)),(bottom-h*.25f)/total);
  float minTop=h*.25f, maxTop=Math.max(minTop,bottom-total*scale);
  float top=Math.max(minTop,Math.min(maxTop,h*st.prayerPosition/100f-panelH*scale/2));
  c.save();c.translate((w-360*scale)/2,top);c.scale(scale,scale);Paint p=new Paint(3);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
  if(!none){p.setShader(new LinearGradient(0,0,0,panelH,top0,bot0,Shader.TileMode.CLAMP));c.drawRoundRect(3,0,357,panelH,15,15,p);p.setShader(null);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);rect(c,p,3,0,354,panelH,rimC);p.setStyle(Paint.Style.FILL);}
  txt(c,p,"مواقيت الصلاة",180,29,25,gold);
  rect(c,p,10,39,340,84,tile);txt(c,p,"الصلاة القادمة • "+place,180,58,15,fg);txt(c,p,N[next]+"  "+time(target,zone),180,80,21,gold);
  txt(c,p,countdown,180,112,32,cd);
  txt(c,p,METHODS[method],180,145,15,muted);
  for(int i=0;i<6;i++){float x=9+(2-i%3)*115,y=155+(i/3)*84;boolean active=i==next&&!tomorrow;int tint=light?PrayerWidget.PRAYER_DEEP[i]:PrayerWidget.PRAYER_TINT[i];
   rect(c,p,x,y,112,80,active?PrayerWidget.PRAYER_TINT[i]:tile);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(active?2:0.8f);rect(c,p,x,y,112,80,active?0xffebce86:light?0x33000000:0x55D9B15C);p.setStyle(Paint.Style.FILL);
   txt(c,p,ICON[i],x+56,y+22,20,active?navy:tint);txt(c,p,N[i],x+56,y+45,18,active?navy:tint);txt(c,p,time(t6[i],zone),x+56,y+68,18,active?navy:fg);}
  float y=panelH+6;
  if(st.prayerBattery){rect(c,p,112,y,136,28,box);int pct=Math.max(0,Math.min(100,level));p.setColor(fg);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);c.drawRoundRect(126,y+7,168,y+21,3,3,p);p.setStyle(Paint.Style.FILL);c.drawRect(169,y+11,172,y+17,p);c.drawRect(129,y+10,129+36*pct/100f,y+18,p);txt(c,p,pct+"%"+(charging?" ⚡":""),207,y+20,18,fg);y+=34;}
  if(dateH>0){rect(c,p,43,y,274,dateH-4,box);y+=20;}
  Calendar today=Calendar.getInstance(zone);
  if(st.prayerGregorian){java.text.SimpleDateFormat f=new java.text.SimpleDateFormat("EEEE، d MMMM yyyy",new Locale("ar","EG"));f.setTimeZone(zone);txt(c,p,f.format(today.getTime()).replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3').replace('٤','4').replace('٥','5').replace('٦','6').replace('٧','7').replace('٨','8').replace('٩','9'),180,y,17,none||!light?0xffffefd0:fg);y+=23;}
  if(st.prayerHijri){android.icu.util.IslamicCalendar hc=new android.icu.util.IslamicCalendar();hc.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);hc.setTimeZone(android.icu.util.TimeZone.getTimeZone(zone.getID()));hc.setTimeInMillis(ms);String[] months={"محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة"};txt(c,p,hc.get(android.icu.util.Calendar.DAY_OF_MONTH)+" "+months[hc.get(android.icu.util.Calendar.MONTH)]+" "+hc.get(android.icu.util.Calendar.YEAR)+" هـ",180,y,17,none?0xffebce86:gold);}
  c.restore();
  // the verse sits at the bottom of the screen in its own framed box, like the dates
  if(st.verse){float vt=Math.max(top+(total-6)*scale+w*.03f,h*.885f-verseBoxH);ClockRenderer.verseBox(c,w,w/2f,vt,vtf,box,none?0x55D9B15C:rimC,none?0xffebce86:gold);}
 }
}
