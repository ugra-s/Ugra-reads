package com.ugra.reads;
import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.graphics.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;

public class MainActivity extends Activity {
    android.content.SharedPreferences prefs;
    JSONArray books;
    LinearLayout root, bar;
    ImageView pageImage;
    WebView web;
    PdfRenderer pdf;
    ParcelFileDescriptor fd;
    ArrayList<String> chapters = new ArrayList<>();
    HashMap<String,byte[]> entries = new HashMap<>();
    int pos=0, theme=0;
    String current="", title="";
    TextView counter;
    boolean reading=false;
    final int[] bg={0xfff7f3e9,0xff181818,0xff000000,0xff30241b,0xff100000};
    final int[] fg={0xff29251f,0xffc9c9c9,0xffbdbdbd,0xffdfbd94,0xffc66b5a};
    int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("library",0);try{books=new JSONArray(prefs.getString("books","[]"));}catch(Exception e){books=new JSONArray();}theme=prefs.getInt("theme",0);library();}
    TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(fg[theme]);t.setPadding(dp(12),dp(10),dp(12),dp(10));return t;}
    void base(){root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(28),dp(12),dp(18));root.setBackgroundColor(bg[theme]);setContentView(root);getWindow().setStatusBarColor(bg[theme]);getWindow().setNavigationBarColor(bg[theme]);}
    void action(LinearLayout l,String s,Runnable r){TextView t=text(s,16);t.setGravity(Gravity.CENTER);l.addView(t,new LinearLayout.LayoutParams(0,dp(52),1));t.setOnClickListener(v->r.run());}
    void library(){reading=false;closeBook();base();TextView heading=text("Your library",32);heading.setTypeface(Typeface.SERIF);root.addView(heading);root.addView(text("UGRA READS  /  A quiet place to read",13));LinearLayout tools=new LinearLayout(this);root.addView(tools);action(tools,"+ Add book",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","application/epub+zip","application/octet-stream"});i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,1);});action(tools,"Appearance",()->themes());ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout list=new LinearLayout(this);list.setOrientation(1);scroll.addView(list);if(books.length()==0)list.addView(text("Your next story awaits.\nImport a PDF or EPUB to begin.",20));for(int j=0;j<books.length();j++){JSONObject b=books.optJSONObject(j);if(b==null)continue;String u=b.optString("uri"),n=b.optString("name");TextView t=text(n+"\n"+(n.toLowerCase().endsWith(".pdf")?"PDF":"EPUB")+"  ·  Page "+(prefs.getInt("pos:"+u,0)+1),19);t.setTypeface(Typeface.SERIF);list.addView(t);t.setOnClickListener(v->open(u,n));t.setOnLongClickListener(v->{new AlertDialog.Builder(this).setMessage("Remove from library?").setPositiveButton("Remove",(d,w)->{for(int k=0;k<books.length();k++)if(books.optJSONObject(k).optString("uri").equals(u)){books.remove(k);break;}save();library();}).setNegativeButton("Cancel",null).show();return true;});}}
    void save(){prefs.edit().putString("books",books.toString()).apply();}
    protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(req!=1||res!=RESULT_OK||data==null)return;Uri u=data.getData();try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);String n="Book";try(Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst())n=c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));}for(int j=0;j<books.length();j++)if(books.optJSONObject(j).optString("uri").equals(u.toString())){open(u.toString(),n);return;}books.put(new JSONObject().put("uri",u.toString()).put("name",n));save();open(u.toString(),n);}catch(Exception e){error(e);}}
    void open(String u,String n){closeBook();current=u;title=n;pos=prefs.getInt("pos:"+u,0);try{if(n.toLowerCase().endsWith(".pdf")){fd=getContentResolver().openFileDescriptor(Uri.parse(u),"r");pdf=new PdfRenderer(fd);}else{loadEpub(Uri.parse(u));}reading=true;reader();}catch(Exception e){closeBook();error(e);}}
    void error(Exception e){Toast.makeText(this,"Cannot open book: "+e.getMessage(),Toast.LENGTH_LONG).show();}
    void closeBook(){if(pdf!=null){pdf.close();pdf=null;fd=null;}else if(fd!=null){try{fd.close();}catch(Exception ignored){}fd=null;}if(web!=null){web.destroy();web=null;}chapters.clear();entries.clear();}
    void loadEpub(Uri u)throws Exception{long total=0;try(ZipInputStream z=new ZipInputStream(getContentResolver().openInputStream(u))){ZipEntry e;byte[] buf=new byte[8192];while((e=z.getNextEntry())!=null){if(e.isDirectory())continue;ByteArrayOutputStream o=new ByteArrayOutputStream();int n;while((n=z.read(buf))>0){total+=n;if(total>100*1024*1024)throw new IOException("EPUB too large");o.write(buf,0,n);}entries.put(e.getName(),o.toByteArray());}}Document c=xml(entries.get("META-INF/container.xml"));String opf=((Element)c.getElementsByTagNameNS("*","rootfile").item(0)).getAttribute("full-path");Document p=xml(entries.get(opf));HashMap<String,String> ids=new HashMap<>();NodeList items=p.getElementsByTagNameNS("*","item");String dir=opf.contains("/")?opf.substring(0,opf.lastIndexOf('/')+1):"";for(int i=0;i<items.getLength();i++){Element a=(Element)items.item(i);ids.put(a.getAttribute("id"),resolve(dir,a.getAttribute("href")));}NodeList spine=p.getElementsByTagNameNS("*","itemref");for(int i=0;i<spine.getLength();i++){String path=ids.get(((Element)spine.item(i)).getAttribute("idref"));if(path!=null&&entries.containsKey(path))chapters.add(path);}if(chapters.isEmpty())throw new IOException("No readable chapters");}
    Document xml(byte[] b)throws Exception{if(b==null)throw new IOException("Missing EPUB metadata");DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);return f.newDocumentBuilder().parse(new ByteArrayInputStream(b));}
    String resolve(String dir,String href){try{return new java.net.URI(null,null,"/"+dir,null).resolve(href).normalize().getPath().substring(1);}catch(Exception e){return dir+href;}}
    void reader(){base();bar=new LinearLayout(this);root.addView(bar);action(bar,"Library",()->library());action(bar,"Theme",()->themes());action(bar,"Bookmark",()->{prefs.edit().putInt("mark:"+current,pos).apply();Toast.makeText(this,"Bookmark saved",0).show();});action(bar,"Go to",()->jump());TextView name=text(title,15);name.setMaxLines(1);root.addView(name);if(pdf!=null){pageImage=new ImageView(this);pageImage.setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(pageImage,new LinearLayout.LayoutParams(-1,0,1));pageImage.setOnTouchListener(new View.OnTouchListener(){float x;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getAction()==0){x=e.getX();return true;}if(e.getAction()==1){float d=e.getX()-x;if(Math.abs(d)>dp(40))move(d<0?1:-1);return true;}return true;}});}else{if(web!=null)web.destroy();web=new WebView(this);web.getSettings().setJavaScriptEnabled(false);web.getSettings().setAllowFileAccess(false);web.getSettings().setAllowContentAccess(false);web.getSettings().setBlockNetworkLoads(true);web.setBackgroundColor(bg[theme]);web.setWebViewClient(new WebViewClient(){public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest q){String path=q.getUrl().getPath();byte[] b=path==null?null:entries.get(path.substring(1));if(b==null)return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));String type=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(path.substring(path.lastIndexOf('.')+1));return new WebResourceResponse(type==null?"application/octet-stream":type,"UTF-8",new ByteArrayInputStream(b));}public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest q){return true;}});root.addView(web,new LinearLayout.LayoutParams(-1,0,1));}LinearLayout bottom=new LinearLayout(this);root.addView(bottom);action(bottom,"‹ Prev",()->move(-1));counter=text("",14);counter.setGravity(Gravity.CENTER);bottom.addView(counter,new LinearLayout.LayoutParams(0,dp(52),1));action(bottom,"Next ›",()->move(1));show();}
    int count(){return pdf!=null?pdf.getPageCount():chapters.size();}
    void move(int d){pos=Math.max(0,Math.min(count()-1,pos+d));show();}
    void show(){if(count()==0)return;pos=Math.max(0,Math.min(count()-1,pos));prefs.edit().putInt("pos:"+current,pos).apply();counter.setText((pos+1)+" / "+count());if(pdf!=null){try(PdfRenderer.Page p=pdf.openPage(pos)){int w=Math.min(1800,getResources().getDisplayMetrics().widthPixels*2),h=Math.max(1,Math.min(3600,(int)((double)w*p.getHeight()/p.getWidth())));Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.eraseColor(Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);pageImage.setImageBitmap(b);if(theme==0)pageImage.clearColorFilter();else{int a=bg[theme],f=fg[theme];float[] m=new float[20];for(int i=0;i<3;i++){int shift=16-i*8;float delta=(((a>>shift)&255)-((f>>shift)&255))/255f; m[i*5]=delta*.299f;m[i*5+1]=delta*.587f;m[i*5+2]=delta*.114f;m[i*5+4]=(f>>shift)&255;}m[18]=1;pageImage.setColorFilter(new ColorMatrixColorFilter(m));}}}else{String path=chapters.get(pos);String html=new String(entries.get(path),java.nio.charset.StandardCharsets.UTF_8);String css="<style>html,body{background:"+hex(bg[theme])+"!important;color:"+hex(fg[theme])+"!important;}body{font-family:serif!important;font-size:20px!important;line-height:1.7!important;padding:16px!important;}p,div,span,h1,h2,h3{color:inherit!important;background:transparent!important;}img{max-width:100%;height:auto;}</style>";html=html.replaceFirst("(?i)</head>",java.util.regex.Matcher.quoteReplacement(css+"</head>"));if(!html.contains(css))html=css+html;web.loadDataWithBaseURL("https://local.book/"+path,html,"text/html","UTF-8",null);}}
    String hex(int c){return String.format("#%06X",c&0xffffff);}
    void themes(){String[] names={"Paper","Soft dark","AMOLED black","Warm night","Midnight red"};new AlertDialog.Builder(this).setTitle("Reading appearance").setSingleChoiceItems(names,theme,(d,w)->{theme=w;prefs.edit().putInt("theme",w).apply();d.dismiss();if(reading)reader();else library();}).setNegativeButton("Close",null).show();}
    void jump(){EditText t=new EditText(this);t.setInputType(2);t.setHint("1 – "+count());new AlertDialog.Builder(this).setTitle("Go to page / chapter").setView(t).setPositiveButton("Go",(d,w)->{try{pos=Integer.parseInt(t.getText().toString())-1;show();}catch(Exception ignored){}}).setNeutralButton("Bookmark",(d,w)->{pos=prefs.getInt("mark:"+current,pos);show();}).setNegativeButton("Cancel",null).show();}
    @Override public void onBackPressed(){if(reading)library();else super.onBackPressed();}
    @Override public boolean onKeyDown(int k,KeyEvent e){if(reading&&(k==KeyEvent.KEYCODE_VOLUME_DOWN||k==KeyEvent.KEYCODE_VOLUME_UP)){move(k==KeyEvent.KEYCODE_VOLUME_DOWN?1:-1);return true;}return super.onKeyDown(k,e);}
    @Override protected void onDestroy(){closeBook();super.onDestroy();}
}
