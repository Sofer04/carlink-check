package local.drive.usbcheck;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.bluetooth.BluetoothAdapter;
import android.net.wifi.WifiManager;
import android.hardware.usb.*;
import android.media.*;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public class Check extends Activity {
    LinearLayout root;
    TextView title,body,count;
    Button prev,next,redo,save;
    int pos,px;
    boolean busy;
    String report="";
    final List<String[]> sections=new ArrayList<>(), pages=new ArrayList<>();
    static final int white=0xfff3f7fa, mint=0xff75e4c4, bg=0xff101923;
    void full(){
        getWindow().getDecorView().setSystemUiVisibility(5894);
    }
    public void onWindowFocusChanged(boolean has){super.onWindowFocusChanged(has);if(has)full();}
    TextView field(LinearLayout parent,int weight,int color){
        TextView v=new TextView(this);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);
        v.setIncludeFontPadding(false);v.setSingleLine(true);
        parent.addView(v,new LinearLayout.LayoutParams(0,-1,weight));return v;
    }
    Button button(LinearLayout bar,String text,int color,View.OnClickListener tap){
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextColor(white);
        b.setBackgroundColor(color);b.setPadding(0,0,0,0);b.setOnClickListener(tap);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(3,0,3,0);
        bar.addView(b,p);return b;
    }
    LinearLayout head,bar;
    public void onCreate(Bundle state){
        super.onCreate(state);full();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(bg);
        head=new LinearLayout(this);root.addView(head,-1,54);
        title=field(head,3,mint);title.setTypeface(Typeface.DEFAULT_BOLD);
        count=field(head,1,white);count.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        body=new TextView(this);body.setTextColor(white);body.setGravity(Gravity.CENTER_VERTICAL);
        body.setIncludeFontPadding(false);body.setLineSpacing(0,1.10f);
        if(Build.VERSION.SDK_INT>=23)body.setBreakStrategy(0);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        bar=new LinearLayout(this);root.addView(bar,-1,60);
        prev=button(bar,"Назад",0xff263c50,v->show(pos-1));
        redo=button(bar,"Обновить",0xff263c50,v->scan());
        save=button(bar,"В файл",0xff263c50,v->{
            try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE,"CarLink.txt"),42);}
            catch(Exception e){Toast.makeText(this,"Нет выбора папки. Сфотографируйте страницы.",Toast.LENGTH_LONG).show();}
        });
        next=button(bar,"Далее",0xff006857,v->show(pos+1));
        setContentView(root);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l==or-ol && b-t==ob-ot)return;
            px=Math.max(12,Math.min((r-l)/26,(b-t)/17));
            root.setPadding(px,0,px,px/2);
            head.getLayoutParams().height=px*2;bar.getLayoutParams().height=px*2;
            for(TextView a:new TextView[]{title,count,body,prev,redo,next,save})a.setTextSize(0,a==body?px:px*.86f);
            root.requestLayout();
        });
        body.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(!busy && !sections.isEmpty() && (r-l!=or-ol||b-t!=ob-ot))paginate();
        });
        root.post(()->{ if(state!=null && state.getString("report")!=null){
            report=state.getString("report");pos=state.getInt("pos");restore();
        }else scan();});
    }
    protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);if(!busy){b.putInt("pos",pos);b.putString("report",report);}
    }
    void restore(){
        sections.clear();
        for(String part:report.split("\u001e")){
            String[] pair=part.split("\u001f",2);if(pair.length==2)sections.add(pair);
        }
        paginate();
    }
    void scan(){
        if(busy)return;
        busy=true;pos=0;title.setText("Диагностика");count.setText("");body.setText("Проверяю магнитолу…");
        prev.setEnabled(false);next.setEnabled(false);redo.setEnabled(false);save.setEnabled(false);
        android.util.DisplayMetrics m=new android.util.DisplayMetrics();getWindowManager().getDefaultDisplay().getRealMetrics(m);
        new Thread(()->{
            String result;
            try{result=collect(m);}catch(Exception e){result="Проверка\u001fОшибка "+e.getClass().getSimpleName();}
            final String saved=result;
            runOnUiThread(()->{
                if(isDestroyed())return;
                report=saved;busy=false;restore();
            });
        }).start();
    }
    void paginate(){
        int h=body.getHeight()-4,w=body.getWidth()-2;
        if(h<px*2||w<10)return;
        pages.clear();
        for(String[] pair:sections){
            String rest=pair[1];
            while(rest.length()>0){
                android.text.StaticLayout layout=new android.text.StaticLayout(rest,body.getPaint(),w,
                    android.text.Layout.Alignment.ALIGN_NORMAL,1.10f,0,false);
                int i=1;
                while(i<layout.getLineCount() && layout.getLineBottom(i)<=h)i++;
                int end=layout.getLineEnd(i-1);
                if(end<rest.length()){
                    int n=rest.lastIndexOf('\n',end-1);
                    if(n>0)end=n+1;
                }
                end=Math.max(1,end);
                pages.add(new String[]{pair[0],rest.substring(0,end).trim()});
                rest=rest.substring(end).trim();
            }
        }
        show(Math.min(pos,pages.size()-1));
    }
    void show(int n){
        if(busy||n<0||n>=pages.size())return;
        pos=n;String[] p=pages.get(n);title.setText(p[0]);body.setText(p[1]);
        count.setText((n+1)+" / "+pages.size());prev.setEnabled(n>0);prev.setAlpha(n>0?1:.4f);
        redo.setEnabled(true);next.setEnabled(true);save.setEnabled(true);
        if(n==pages.size()-1){next.setText("В начало");next.setOnClickListener(v->show(0));}
        else {next.setText("Далее");next.setOnClickListener(v->show(pos+1));}
    }
    static String clean(String s){return s==null||s.trim().isEmpty()?"нет данных":s.replaceAll("[\\p{Cntrl}]+"," ").trim();}
    static String mb(long b){return b/1048576+" МиБ";}
    static void section(StringBuilder out,String name,String text){
        out.append(name).append('\u001f').append(text.trim()).append('\u001e');
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=42||result!=RESULT_OK||data==null||data.getData()==null)return;
        String text=report.replace("\u001f","\n").replace("\u001e","\n\n");
        new Thread(()->{
            try(OutputStream s=getContentResolver().openOutputStream(data.getData())){
                s.write(text.getBytes("UTF-8"));
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Ошибка записи",Toast.LENGTH_LONG).show());return;}
            runOnUiThread(()->Toast.makeText(this,"Отчёт сохранён",Toast.LENGTH_SHORT).show());
        }).start();
    }
    String readProperty(String key){
        try(BufferedReader br=new BufferedReader(new InputStreamReader(
                new ProcessBuilder("/system/bin/getprop",key).start().getInputStream()))){
            String s=br.readLine();
            if(s!=null&&!s.trim().isEmpty())return clean(s);
        }catch(Exception ignored){}
        return "нет данных";
    }
    String packageState(String id){
        try{
            PackageInfo p=getPackageManager().getPackageInfo(id,PackageManager.GET_DISABLED_COMPONENTS);
            return (p.applicationInfo.enabled?"вкл. ":"откл. ")+clean(p.versionName);
        }catch(Exception ex){return "не виден";}
    }
    String properties(){
        StringBuilder values=new StringBuilder();
        Set<String> keys=new HashSet<>(Arrays.asList("ro.board.platform","ro.product.board","ro.soc.model","ro.hardware",
            "ro.build.version.security_patch","ro.product.cpu.abi","ro.build.version.mcu","ro.mcu.version",
            "persist.sys.mcu.version","ro.fyt.platform","ro.fyt.manufacturer","sys.mcu.version","ro.vendor.mcu.version","ro.build.mcu"));
        boolean mcu=false;
        try{
            ProcessBuilder pb=new ProcessBuilder("/system/bin/getprop");
            try(BufferedReader br=new BufferedReader(new InputStreamReader(pb.start().getInputStream()))){
                String line;
                while((line=br.readLine())!=null){
                    int end=line.indexOf("]: [");if(end<2||!line.endsWith("]"))continue;
                    String key=line.substring(1,end);
                    if(!keys.contains(key))continue;
                    String v=line.substring(end+4,line.length()-1).trim();if(v.isEmpty())continue;
                    if(key.contains("mcu"))mcu=true;
                    values.append(key+"  "+clean(v)+"\n");
                }
            }
        }catch(Exception ignored){}
        if(!mcu)values.insert(0,"Версия MCU не найдена\n");
        return values.toString();
    }
    String details(PackageInfo p){
        StringBuilder s=new StringBuilder();
        try{
            PackageInfo f=getPackageManager().getPackageInfo(p.packageName,PackageManager.GET_SERVICES|PackageManager.GET_PERMISSIONS);
            s.append("Целевой API  "+p.applicationInfo.targetSdkVersion+"\n");
            if(f.services!=null)for(ServiceInfo svc:f.services){
                String name=svc.name.startsWith(p.packageName+".")?svc.name.substring(p.packageName.length()+1):svc.name;
                s.append("Служба  "+name+(svc.exported?"  (экспорт)":"")+"\n");
            }
            if(f.requestedPermissions!=null)for(int i=0;i<f.requestedPermissions.length;i++){
                String key=f.requestedPermissions[i];
                if(key.toUpperCase(Locale.ROOT).matches(".*(AUDIO|USB|BLUETOOTH|WIFI|CARLINK|MCU|CAR_SERVICE).*")){
                    String mark=f.requestedPermissionsFlags==null?"?":(f.requestedPermissionsFlags[i]&2)!=0?"+":"−";
                    s.append(mark+" "+key.replace("android.permission.","")+"\n");
                }
            }
        }catch(Exception e){s.append("Метаданные недоступны\n");}
        Set<String> libs=new TreeSet<>();
        try{
            File[] files=new File(p.applicationInfo.nativeLibraryDir).listFiles();
            if(files!=null)for(File file:files)if(file.getName().endsWith(".so"))libs.add(file.getName());
            try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(p.applicationInfo.sourceDir)){
                Enumeration<? extends java.util.zip.ZipEntry> en=zip.entries();
                while(en.hasMoreElements()){
                    String n=en.nextElement().getName();
                    if(n.startsWith("lib/")&&n.endsWith(".so"))libs.add(n.substring(n.lastIndexOf('/')+1));
                }
            }
        }catch(Exception ignored){}
        s.append(libs.isEmpty()?"Библиотеки не видны":"Библиотеки  "+android.text.TextUtils.join(", ",libs));
        return s.toString();
    }
    String collect(android.util.DisplayMetrics m){
        StringBuilder out=new StringBuilder(),apps=new StringBuilder(),usb=new StringBuilder(),video=new StringBuilder();
        PackageManager pm=getPackageManager();
        String best="не найден среди видимых";
        int score=0,devices=0;
        PackageInfo candidate=null;
        try{
            for(PackageInfo p:pm.getInstalledPackages(0)){
                try{
                    String label=clean(p.applicationInfo.loadLabel(pm).toString());
                    String id=(label+" "+p.packageName).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
                    int rank=id.contains("carlink")?3:id.matches(".*(zlink|tlink|autokit|speedplay|carplay|phonelink|carletter|carbitlink|easyconnect|autoplaybox|carconnect|carabc|carkit).*")?1:0;
                    if(rank==0 || p.packageName.equals(getPackageName()))continue;
                    String line=label+"  "+clean(p.versionName);
                    if(rank>score){score=rank;best=line;candidate=p;}
                    apps.append(line+"  ("+p.versionCode+")\n"+p.packageName+"\n"+
                        ((p.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0?"Системное":"Пользовательское")+
                        (p.applicationInfo.enabled?"":" · отключено")+"\n");
                    try{
                        ServiceInfo[] services=pm.getPackageInfo(p.packageName,PackageManager.GET_SERVICES).services;
                        if(services!=null){
                            int exported=0;for(ServiceInfo s:services)if(s.exported)exported++;
                            apps.append("Служб "+services.length+", экспорт "+exported+"\n");
                        }
                    }catch(Exception ignored){}
                }catch(Exception ignored){}
            }
        }catch(Exception ex){best="список недоступен";}
        String host=pm.hasSystemFeature("android.hardware.usb.host")?"заявлен":"не заявлен";
        try{
            for(UsbDevice d:((UsbManager)getSystemService(USB_SERVICE)).getDeviceList().values()){
                devices++;
                usb.append(String.format(Locale.US,"%04X:%04X  класс %02X\n",d.getVendorId(),d.getProductId(),d.getDeviceClass()));
                if(matches(d))usb.append("Фильтр Open Headunit 4.2.0 совпал\n");
                for(int i=0;i<d.getInterfaceCount();i++){
                    UsbInterface f=d.getInterface(i);
                    usb.append(String.format(Locale.US,"  #%d   %02X/%02X/%02X   EP %d\n",i,f.getInterfaceClass(),f.getInterfaceSubclass(),f.getInterfaceProtocol(),f.getEndpointCount()));
                }
            }
        }catch(Exception ex){usb.append("Опрос USB недоступен\n");devices=-1;}
        String bt="нет данных",wifi=bt,band=bt;
        try{BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();bt=a==null?"не виден":a.isEnabled()?"вкл.":"выкл.";}catch(Exception ignored){}
        try{
            WifiManager a=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
            if(a!=null){wifi=a.isWifiEnabled()?"вкл.":"выкл.";band=a.is5GHzBandSupported()?"да":"не заявлено";}
        }catch(Exception ignored){}
        ActivityManager.MemoryInfo ram=new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(ram);
        String cpu=Build.HARDWARE;
        try(BufferedReader br=new BufferedReader(new FileReader("/proc/cpuinfo"))){
            String line;while((line=br.readLine())!=null){
                if(line.startsWith("Hardware")||line.startsWith("model name")){
                    cpu=clean(line.substring(line.indexOf(':')+1));break;
                }
            }
        }catch(Exception ignored){}
        int avc=0;
        try{
            for(MediaCodecInfo c:new MediaCodecList(MediaCodecList.ALL_CODECS).getCodecInfos()){
                if(c.isEncoder())continue;
                for(String type:c.getSupportedTypes()){
                    if(!type.startsWith("video/"))continue;
                    String t=type.substring(6);
                    if(t.equals("avc")){avc++;t="H.264";}
                    if(t.equals("hevc"))t="H.265";
                    String line=t+"  "+c.getName();
                    if(Build.VERSION.SDK_INT>=29)line+=c.isHardwareAccelerated()?" (апп.)":"";
                    if(t.equals("H.264")||t.equals("H.265"))video.insert(0,line+"\n");
                    else video.append(line+"\n");
                }
            }
        }catch(Exception ex){video.append("Опрос декодеров неполный\n");}
        String screen=m.widthPixels+" × "+m.heightPixels;
        String link=score==1?"Кандидат": "CarLink";
        section(out,"CarPlay на FYT","Android API  "+Build.VERSION.SDK_INT+
            "\npersist.lsec.iphone_usb = "+readProperty("persist.lsec.iphone_usb")+
            "\nsys.fyt.bluetooth_type = "+readProperty("sys.fyt.bluetooth_type")+
            "\nШтатный  "+packageState("com.syu.carlink")+
            "\nНовый  "+packageState("com.carlink.app")+
            "\nUSB-устройств  "+(devices<0?"?":devices)+
            "\nНет данных ≠ выключено");
        section(out,"Магнитола",clean(Build.MODEL)+"\nAndroid "+Build.VERSION.RELEASE+"   •   "+screen+"\n"+
            link+" — "+best+"\nОЗУ "+mb(ram.totalMem)+"   •   H.264 × "+avc+"\nUSB-устройств "+(devices<0?"?":devices)+"   •   BT "+bt+"\nWi-Fi "+wifi+"   •   5 ГГц "+band);
        section(out,"Поиск CarLink",apps.length()==0?"Среди видимых приложений совпадений по имени нет.\nОткройте настройки Android → Приложения → CarLink и сфотографируйте сведения о нём.":apps.toString());
        section(out,"Процессор и ОЗУ","Производитель  "+Build.MANUFACTURER+"\nПлата  "+Build.BOARD+"  /  "+Build.HARDWARE+
            "\nCPU  "+cpu+"\nABI  "+android.text.TextUtils.join(", ",Build.SUPPORTED_ABIS)+"\nЯдер доступно  "+Runtime.getRuntime().availableProcessors()+
            "\nОЗУ  "+mb(ram.totalMem)+", доступно "+mb(ram.availMem)+"\nЭкран  "+screen+"   "+m.densityDpi+" dpi\nСборка  "+clean(Build.DISPLAY));
        section(out,"USB","USB Host  "+host+"\n"+(usb.length()==0?"Нет видимых USB-устройств.":usb.toString())+"\nВстроенный модуль может быть скрыт от Android.");
        section(out,"Беспроводная связь","Bluetooth  "+bt+"\nBluetooth LE  "+feature(pm,"android.hardware.bluetooth_le")+"\nWi-Fi  "+wifi+"\nWi-Fi 5 ГГц  "+band+"\nWi-Fi Direct  "+feature(pm,"android.hardware.wifi.direct")+"\nМикрофон  "+feature(pm,"android.hardware.microphone"));
        String storage="";
        try{StatFs fs=new StatFs(Environment.getDataDirectory().getPath());storage="Свободно  "+mb(fs.getAvailableBytes())+" из "+mb(fs.getTotalBytes())+"\n";}catch(Exception ignored){}
        section(out,"Прошивка и память",storage+properties());
        if(candidate!=null)section(out,"Данные приложения",candidate.packageName+"\n"+details(candidate));
        section(out,"Видеодекодеры",video.length()==0?"Список недоступен":video.toString());
        return out.toString();
    }
    String feature(PackageManager pm,String name){return pm.hasSystemFeature(name)?"заявлено":"не заявлено";}

    boolean matches(UsbDevice d){
        int pid=d.getProductId();
        if(d.getVendorId()!=0x1314 || (pid!=0x1520 && pid!=0x1521) || d.getInterfaceCount()!=1)return false;
        UsbInterface f=d.getInterface(0);
        if(f.getInterfaceClass()!=255 || f.getInterfaceProtocol()!=0 || f.getEndpointCount()!=2)return false;
        UsbEndpoint a=f.getEndpoint(0), b=f.getEndpoint(1);
        if(a.getType()!=2 || b.getType()!=2 || a.getDirection()==b.getDirection())return false;
        return (d.getDeviceClass()==239 && f.getInterfaceSubclass()==240) ||
            (pid==0x1520 && d.getDeviceClass()==0 && f.getInterfaceSubclass()==255);
    }
}
