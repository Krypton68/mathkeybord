import android.view.*;
import android.widget.*;
import android.view.inputmethod.*;
import org.robolectric.util.ReflectionHelpers;
import android.graphics.*;
import android.content.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import fr.mathkeyboard.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, manifest=Config.NONE, qualifiers="w392dp-h820dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Preview {
  static View find(View v, String s) {
    if(s.equals(v.getContentDescription())) return v;
    if (v instanceof TextView && ((TextView)v).getText().toString().equals(s)) return v;
    if(v instanceof ViewGroup g) for(int i=0;i<g.getChildCount();i++){View r=find(g.getChildAt(i),s); if(r!=null)return r;}
    return null;
  }
  static View clickable(View v,String s) {
    if(v.isClickable() && (s.equals(v.getContentDescription()) || v instanceof TextView && ((TextView)v).getText().toString().equals(s))) return v;
    if(v instanceof ViewGroup g) for(int i=0;i<g.getChildCount();i++){View r=clickable(g.getChildAt(i),s); if(r!=null)return r;}
    return null;
  }
  static void tap(View v,String s) {View z=clickable(v,s); Assert.assertNotNull(s,z);z.performClick();}
  static void seq(View v,String... keys) {for(String s:keys) tap(v,s);}
  static android.os.Bundle speech(String text) {
    android.os.Bundle data=new android.os.Bundle();
    java.util.ArrayList<String> results=new java.util.ArrayList<>();
    results.add(text);
    data.putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION,results);
    return data;
  }
  static org.robolectric.shadows.ShadowSpeechRecognizer engine() {
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    return org.robolectric.Shadows.shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer());
  }
  @Test public void dictation32() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"abc32",1176,0);
    tap(v,"Saisie vocale");
    Assert.assertEquals(MicrophonePermission.class.getName(),org.robolectric.Shadows.shadowOf(k.getApplication()).getNextStartedActivity().getComponent().getClassName());
    Assert.assertNull(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer());
    MicrophonePermission prompt=Robolectric.buildActivity(MicrophonePermission.class).setup().get();
    android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    Assert.assertNotNull(dialog);
    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    prompt.onRequestPermissionsResult(32,new String[]{android.Manifest.permission.RECORD_AUDIO},new int[]{-1});
    Assert.assertEquals("Paramètres",org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().getButton(-1).getText().toString());
    prompt.finish();
    org.robolectric.Shadows.shadowOf(k.getApplication()).grantPermissions(android.Manifest.permission.RECORD_AUDIO);
    tap(v,"Saisie vocale");
    Assert.assertNotNull(find(v,"Réessayer"));
    tap(v,"Retour");
    var pm=org.robolectric.Shadows.shadowOf(k.getPackageManager());
    ComponentName component=new ComponentName("example.voice","example.voice.Service");
    pm.addServiceIfNotPresent(component).exported=true;
    pm.addIntentFilterForService(component,new IntentFilter("android.speech.RecognitionService"));
    Assert.assertTrue(android.speech.SpeechRecognizer.isRecognitionAvailable(k));
    tap(v,"Saisie vocale");
    var first=engine();
    Assert.assertEquals("fr-FR",first.getLastRecognizerIntent().getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE));
    first.triggerOnReadyForSpeech(null);
    first.triggerOnPartialResults(speech("Bonjour"));
    Assert.assertEquals("",ed.getText().toString());
    Assert.assertNotNull(find(v,"Bonjour"));
    first.triggerOnResults(speech("Bonjour tout le monde"));
    Assert.assertEquals("Bonjour tout le monde",ed.getText().toString());
    Assert.assertTrue(first.isDestroyed());
    tap(v,"Saisie vocale");
    var second=engine();
    second.triggerOnResults(speech("comment ça va"));
    Assert.assertEquals("Bonjour tout le monde comment ça va",ed.getText().toString());
    tap(v,"Saisie vocale");
    engine().triggerOnResults(speech("à la ligne"));
    Assert.assertTrue(ed.getText().toString().endsWith("\n"));
    ed.setText("");
    tap(v,"Saisie vocale");
    engine().triggerOnResults(speech("HLN"));
    Assert.assertEquals("HLN",ed.getText().toString());
    ed.setText("");
    seq(v,"Saisie vocale","Maths");
    engine().triggerOnResults(speech("un sur racine carrée de x"));
    Assert.assertEquals("1/√(x)",ed.getText().toString());
    ed.setText("");
    tap(v,"Saisie vocale");
    var stalled=engine();
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(13));
    Assert.assertTrue(stalled.isDestroyed());
    Assert.assertNotNull(find(v,"Réessayer"));
    tap(v,"Retour");
    seq(v,"MAT","Saisie vocale");
    var naturalLog=engine();
    naturalLog.triggerOnReadyForSpeech(null);
    naturalLog.triggerOnPartialResults(speech("HLN"));
    Assert.assertNotNull(find(v,"ln("));
    naturalLog.triggerOnPartialResults(speech("HLN de x"));
    Assert.assertNotNull(find(v,"ln(x)"));
    Assert.assertEquals("",ed.getText().toString());
    shot(v,"voiceLn108",1176,0);
    naturalLog.triggerOnResults(speech("HLN de x"));
    Assert.assertEquals("ln(x)",ed.getText().toString());
    seq(v,"Graphe","Tableau de variation","f′(x)");
    Assert.assertNotNull(find(v,"f′(x) = 1/x"));
    seq(v,"‹ Graphe","Retour");
    ed.setText("");
    tap(v,"Saisie vocale");
    engine().triggerOnResults(speech("HLN"));
    Assert.assertEquals("ln(",ed.getText().toString());
    seq(v,"e",")","Calculer");
    Assert.assertEquals("ln(e) = 1",ed.getText().toString());
    ed.setText("");
    tap(v,"Saisie vocale");
    var maths=engine();
    maths.triggerOnReadyForSpeech(null);
    for(float level:new float[]{1,3,7,5,0,9,10,5,4,0,7,4,1}) maths.triggerOnRmsChanged(level);
    maths.triggerOnPartialResults(speech("deux x au carré moins cinq x plus deux"));
    Assert.assertNotNull(find(v,"2x²−5x+2"));
    shot(v,"voice32",1176,0);
    tap(v,"Terminer");
    maths.triggerOnEndOfSpeech();
    maths.triggerOnResults(speech("2 x au carré moins cinq x plus deux"));
    Assert.assertEquals("2x²−5x+2",ed.getText().toString());
    seq(v,"Graphe","Retour","Outils","Dériver","Modifier f(x)","Saisie vocale");
    engine().triggerOnResults(speech("sinus de x"));
    Assert.assertNotNull(find(v,"sin(x)│"));
    seq(v,"OK","Dériver");
    Assert.assertEquals("2x²−5x+2",ed.getText().toString());
    seq(v,"Fermer","ABC","Saisie vocale");
    var canceled=engine();
    canceled.triggerOnPartialResults(speech("test"));
    tap(v,"Annuler");
    Assert.assertTrue(canceled.isDestroyed());
    canceled.triggerOnResults(speech("jamais inséré"));
    tap(v,"Saisie vocale");
    var failed=engine();
    failed.triggerOnError(android.speech.SpeechRecognizer.ERROR_NO_MATCH);
    Assert.assertTrue(failed.isDestroyed());
    tap(v,"Réessayer");
    var retry=engine();
    Assert.assertNotSame(failed,retry);
    failed.triggerOnResults(speech("résultat tardif"));
    k.onWindowHidden();
    Assert.assertTrue(retry.isDestroyed());
    retry.triggerOnResults(speech("résultat tardif"));
    Assert.assertEquals("2x²−5x+2",ed.getText().toString());
    seq(v,"MAT","³⁄₄","Saisie vocale");
    engine().triggerOnResults(speech("douze"));
    seq(v,"Dénominateur ↓","Saisie vocale");
    engine().triggerOnResults(speech("34"));
    tap(v,"Terminé");
    Assert.assertEquals("2x²−5x+2¹²⁄₃₄",ed.getText().toString());
    ed.setText("2x²−5x+2");
    tap(v,"Saisie vocale");
    var switcher=engine();
    EditorInfo privateInfo=new EditorInfo();
    privateInfo.inputType=android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;
    ReflectionHelpers.setField(k,"mInputEditorInfo",privateInfo);
    k.onStartInput(privateInfo,false);
    Assert.assertTrue(switcher.isDestroyed());
    Assert.assertEquals(View.GONE,find(v,"Saisie vocale").getVisibility());
    tap(v,"Saisie vocale");
    Assert.assertSame(switcher,engine());
    Assert.assertEquals("2x²−5x+2",ed.getText().toString());
  }
  @Test public void calculus31() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"start31",1176,0);
    seq(v,"MAT","2","x","²","−","5","x","+","2","Outils","Factoriser","Factoriser","Voir les étapes");
    Assert.assertNotNull(find(v,"(2x − 1) · (x − 2)"));
    shot(v,"factor31",1176,0);
    tap(v,"Fermer");
    ed.setText("sinx");ed.setSelection(ed.length());
    seq(v,"Graphe","Tableau de variation","f′(x)");
    Assert.assertNotNull(find(v,"f′(x) = cos(x)"));
    shot(v,"sin31",1176,0);
    tap(v,"RAD");Assert.assertNotNull(find(v,"DEG"));
    shot(v,"sinDeg31",1176,0);
    seq(v,"DEG","f″(x)");
    Assert.assertNotNull(find(v,"f″(x) = −sin(x)"));
    seq(v,"‹ Graphe","Retour");
    ed.setText("logx");ed.setSelection(ed.length());
    seq(v,"Graphe","Tableau de variation","Avec limites","f′(x)");
    Assert.assertNotNull(find(v,"f′(x) = 1/(x·ln(10))"));
    shot(v,"log31",1176,0);
    tap(v,"f″(x)");Assert.assertNotNull(find(v,"f″(x) = −1/(x²·ln(10))"));
    seq(v,"‹ Graphe","Retour","Outils","Dériver","Dériver");
    shot(v,"derivative31",1176,0);
    tap(v,"Fermer");ed.setText("x²");ed.setSelection(ed.length());
    seq(v,"Outils","Intégrale","Calculer");shot(v,"integral31",1176,0);
    tap(v,"Copier F(x)");Assert.assertEquals("x³/3",k.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
    seq(v,"Fermer","Graphe","Courbes","Aire","Calculer et colorier");shot(v,"area31",1176,0);
    Assert.assertNotNull(find(v,"Insérer F(x)"));
    ed.setSelection(0,ed.length());tap(v,"Insérer F(x)");
    Assert.assertEquals("x³/3",ed.getText().toString());
  }
  @Test public void exactAngles106() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    seq(v,"MAT","RAD","cos","3","0",")","Calculer");
    String line="cos(30) = √3/2 ≈ 0,866025403784";
    Assert.assertEquals(line,ed.getText().toString());
    for(String original:new String[]{line,"cos(30) = 0,866025403784","cos(30)"}) {
      ed.setText(original);ed.setSelection(ed.length());
      seq(v,"Outils","Exact / décimal");
      Assert.assertNotNull(find(v,"cos(30)"));
      tap(v,"Calculer");
      Assert.assertNotNull(find(v,"√3/2"));
      Assert.assertNotNull(find(v,"30° = π/6 rad"));
      Assert.assertNotNull(find(v,"≈ 0,866025403784"));
      if(original.equals(line)) shot(v,"cos30deg106",1176,0);
      tap(v,"Copier");
      Assert.assertEquals("√3/2",k.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
      tap(v,"Décimal");
      Assert.assertNotNull(find(v,"0,866025403784"));
      tap(v,"Forme exacte");
      Assert.assertEquals(original,ed.getText().toString());
      ed.setSelection(0,ed.length());tap(v,"Insérer");
      Assert.assertEquals("√3/2",ed.getText().toString());
    }
    ed.setText("");
    seq(v,"DEG","cos","π","÷","6",")","Calculer");
    Assert.assertEquals("cos(π÷6) = √3/2 ≈ 0,866025403784",ed.getText().toString());
    seq(v,"Outils","Exact / décimal","Calculer","Voir les étapes");
    Assert.assertNotNull(find(v,"√3/2"));
    shot(v,"cosRad106",1176,0);tap(v,"Fermer");
    ed.setText("");
    seq(v,"cos","3","0",")","Calculer","Outils","Exact / décimal","Calculer");
    Assert.assertTrue(ed.getText().toString().startsWith("cos(30) ≈ "));
    Assert.assertNull(find(v,"√3/2"));
    Assert.assertNull(find(v,"Forme exacte"));
    tap(v,"Fermer");ed.setText("");
    seq(v,"RAD","sin","3","0",")","Calculer");
    Assert.assertEquals("sin(30) = 1/2 = 0,5",ed.getText().toString());
    seq(v,"Outils","Exact / décimal","Calculer");
    Assert.assertNotNull(find(v,"1/2"));
    Assert.assertNotNull(find(v,"= 0,5"));
  }
  @Test public void tools() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"start30",1176,0);
    seq(v,"MAT","Outils");shot(v,"outils",1176,0);
    tap(v,"Résoudre");shot(v,"equation",1176,0);
    seq(v,"Résoudre","Voir les étapes");shot(v,"solutions",1176,0);
    Assert.assertNotNull(find(v,"x = 2  ou  3"));tap(v,"Insérer");
    Assert.assertEquals("x = 2  ou  3",ed.getText().toString());ed.setText("");
    seq(v,"Outils","Exact / décimal","Calculer","Décimal","Forme exacte","Insérer");
    Assert.assertEquals("1/2",ed.getText().toString());ed.setText("");
    seq(v,"Outils","Saisie","Fraction empilée");shot(v,"stacked",1176,0);
    seq(v,"Modifier le numérateur","2","x","²","OK","Insérer");
    Assert.assertEquals("(2x²)/(√(x))",ed.getText().toString());ed.setText("");
    seq(v,"Outils","Sciences");shot(v,"science",1176,0);
    seq(v,"Éléments");shot(v,"periodic",1176,0);
    tap(v,"Agrandir les cases");shot(v,"largePeriodic",1176,0);
    seq(v,"Fe","Insérer Fe");Assert.assertEquals("Fe",ed.getText().toString());ed.setText("");
    seq(v,"Outils","Sciences","Équilibrer","Équilibrer","Voir les étapes");shot(v,"balanced",1176,0);
    Assert.assertNotNull(find(v,"4Fe + 3O₂ → 2Fe₂O₃"));
    seq(v,"Fermer","Outils","Sciences","Formules","Force");shot(v,"force",1176,0);
    seq(v,"Modifier Masse (kg)","2","0","OK","Calculer","Insérer");
    Assert.assertEquals("196,2 N",ed.getText().toString());ed.setText("");
    seq(v,"Outils","Données","Statistiques","Calculer");shot(v,"chart",1176,0);
    seq(v,"Fermer","Outils","Sciences","Unités","Température","Modifier Valeur","0","OK");
    Assert.assertNotNull(find(v,"273,15 K"));
    seq(v,"Fermer","Outils","Matrices","Inverse","Calculer");shot(v,"inverse",1176,0);
    seq(v,"Fermer","Outils","Saisie","Historique","Activer l’historique","Fermer","2","+","2","Calculer","Outils","Saisie","Historique");
    Assert.assertNotNull(find(v,"2+2 = 4"));tap(v,"Désactiver");Assert.assertNull(find(v,"2+2 = 4"));
    seq(v,"Fermer","Outils","Lycée","Prépa");Assert.assertNotNull(find(v,"Pour toi  ·  Prépa"));
    seq(v,"Saisie","Symboles","Chercher par nom…","A","l","p","h","a","OK");
    clickable(v,"α").performLongClick();seq(v,"★ Favoris","α");
    Assert.assertTrue(ed.getText().toString().endsWith("α"));
    ed.setText("x²−2");ed.setSelection(ed.length());tap(v,"Graphe");shot(v,"graph30",1176,0);
    tap(v,"Étudier");shot(v,"study30",1176,0);Assert.assertNotNull(find(v,"Tableau de signes de f"));
    seq(v,"Fermer","Courbes");shot(v,"curves",1176,0);
    seq(v,"+ Courbe","OK");shot(v,"compare30",1176,0);
    seq(v,"Courbes","Intersections");shot(v,"hits",1176,0);
    seq(v,"Fermer","Courbes","Aire","Calculer et colorier","Fermer");shot(v,"area30",1176,0);
    seq(v,"Courbes","Tangente");shot(v,"tangent30",1176,0);
    seq(v,"Courbes","Valeurs","Afficher");shot(v,"values30",1176,0);
    seq(v,"Fermer","Courbes","Exporter en PNG");
    Assert.assertTrue(new File(k.getCacheDir(),"export-graphe.png").length()>1000);
    java.nio.file.Files.copy(new File(k.getCacheDir(),"export-graphe.png").toPath(),new File("export30.png").toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    SaveGraph save=Robolectric.buildActivity(SaveGraph.class).setup().get();
    Assert.assertEquals(Intent.ACTION_CREATE_DOCUMENT,org.robolectric.Shadows.shadowOf(save).getNextStartedActivityForResult().intent.getAction());
    Assert.assertEquals("x²−2",ed.getText().toString());
    seq(v,"MAT","Outils","Étudier","OK");
    Assert.assertNotNull(find(v,"Tableau de signes de f"));
    seq(v,"Fermer","Retour","Outils","Saisie","Copier la formule");
    Assert.assertEquals("x²−2",k.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
    EditorInfo privateInfo=new EditorInfo();
    privateInfo.inputType=android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD;
    ReflectionHelpers.setField(k,"mInputEditorInfo",privateInfo);
    seq(v,"MAT","Outils","Saisie","Historique");
    Assert.assertNotNull(find(v,"Historique indisponible dans ce champ privé."));
    seq(v,"Fermer","Graphe");Assert.assertNotNull(find(v,"f(x) = sin(x)"));
  }
  static void shot(View v, String name,int w,int h) throws Exception {
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,h==0?View.MeasureSpec.UNSPECIFIED:View.MeasureSpec.EXACTLY));
    v.layout(0,0,w,v.getMeasuredHeight());
    if(find(v,"‹ Graphe")!=null) {
      ViewGroup scroller=(ViewGroup)((ViewGroup)v).getChildAt(4);
      View grid=scroller.getChildAt(0);
      Assert.assertTrue(name+" width",grid.getWidth()>=scroller.getWidth()-1);
      Assert.assertTrue(name+" height",grid.getHeight()>0);
    }
    Bitmap b=Bitmap.createBitmap(w,v.getHeight(),Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    try(FileOutputStream out=new FileOutputStream(name+".png")) { b.compress(Bitmap.CompressFormat.PNG,100,out); }
  }
  @Test @Config(qualifiers="w320dp-h568dp-xhdpi") public void small() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();host.setContentView(v);
    shot(v,"small",640,0);
    checkLetterWidths(v,false);
    Assert.assertTrue(clickable(v,"a").performLongClick());
    shot(v,"smallAt311",640,0);
    Assert.assertTrue(clickable(v,"@").getWidth()>=clickable(v,"a").getWidth());
    tap(v,"Fermer les variantes");
    Assert.assertTrue(clickable(v,"e").performLongClick());
    shot(v,"smallAccent37",640,0);
    Assert.assertTrue(clickable(v,"é").getWidth()>=76);
    tap(v,"Fermer les variantes");
    tap(v,"MAT");shot(v,"smallmat",640,0);tap(v,"Graphe");shot(v,"smallgraph",640,0);
    tap(v,"Tableau de variation");shot(v,"smalltable",640,0);
    HorizontalScrollView grid=(HorizontalScrollView)((ViewGroup)v).getChildAt(4);
    grid.scrollTo(grid.getChildAt(0).getWidth(),0);
    Assert.assertTrue(grid.getScrollX()>0);
    shot(v,"smallright",640,0);
    tap(v,"Avec limites");shot(v,"smallLimits",640,0);
    tap(v,"‹ Graphe");tap(v,"Courbes");tap(v,"1/x");tap(v,"Tableau de variation");tap(v,"Avec limites");
    shot(v,"smallPole",640,0);
    tap(v,"‹ Graphe");tap(v,"Retour");tap(v,"Fraction");shot(v,"smallfrac",640,0);
    tap(v,"MAT+");shot(v,"smallAlgebra36",640,0);
    tap(v,"Géométrie");shot(v,"smallGeometry36",640,0);
    tap(v,"Analyse");shot(v,"smallAnalysis36",640,0);
    seq(v,"MAT","Outils");shot(v,"smallTools",640,0);
    seq(v,"Sciences","Éléments");shot(v,"smallPeriodic",640,0);
  }
  @Test public void setup() throws Exception {
    Setup a=Robolectric.buildActivity(Setup.class).setup().get(); View scroll=((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
    shot(scroll,"setup",1176,2460); tap(scroll,"Papier");shot(scroll,"setlight",1176,2460);
  }
  static void twoFingers(View view,long start,int millis,int action,float gap) {
    MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[2];
    MotionEvent.PointerCoords[] pts=new MotionEvent.PointerCoords[2];
    for(int i=0;i<2;i++) {
      props[i]=new MotionEvent.PointerProperties();props[i].id=i;
      props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
      pts[i]=new MotionEvent.PointerCoords();pts[i].pressure=1;pts[i].size=1;
      pts[i].x=500+(i==0?-gap:gap);pts[i].y=245;
    }
    MotionEvent e=MotionEvent.obtain(start,start+millis,action,2,props,pts,0,0,1,1,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
    view.dispatchTouchEvent(e);e.recycle();
  }
  static void pause(long millis) {
    Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis));
  }
  static void finger(View key,int action) {
    long t=android.os.SystemClock.uptimeMillis();
    float x=action==MotionEvent.ACTION_MOVE ? -5 : key.getWidth()/2f;
    MotionEvent event=MotionEvent.obtain(t,t,action,x,key.getHeight()/2f,0);
    Assert.assertTrue(key.dispatchTouchEvent(event));
    event.recycle();
  }
  @Test public void backspace33() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    // Deliver keys to Android's real editor synchronously instead of through a remote app.
    InputConnection ic=new InputConnectionWrapper(ed.onCreateInputConnection(new EditorInfo()),false) {
      @Override public boolean sendKeyEvent(KeyEvent event) { return ed.dispatchKeyEvent(event); }
    };
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    final String del="Effacer un caractère";
    for(String tab:new String[]{"123","Grec","MAT+","MAT","ABC"}) {
      tap(v,tab);
      Assert.assertNull(find(v,"Effacer la ligne"));
      View key=clickable(v,del);
      ViewGroup row=(ViewGroup)key.getParent();
      View enter=clickable(v,"Entrée");
      ViewGroup below=(ViewGroup)enter.getParent();
      Assert.assertSame(below,((ViewGroup)v).getChildAt(((ViewGroup)v).indexOfChild(row)+1));
      Assert.assertSame(enter,below.getChildAt(below.getChildCount()-1));
      Assert.assertSame(key,row.getChildAt(row.getChildCount()-1));
    }
    shot(v,"abc33",1176,0);
    View key=clickable(v,del);
    ed.setText("avant\nexemple\naprès");ed.setSelection(9);
    finger(key,MotionEvent.ACTION_DOWN);
    pause(150);
    finger(key,MotionEvent.ACTION_UP);
    pause(850);
    Assert.assertEquals("avant\nexmple\naprès",ed.getText().toString());
    ed.setText("123456789");ed.setSelection(9);
    finger(key,MotionEvent.ACTION_DOWN);
    Assert.assertEquals("12345678",ed.getText().toString());
    pause(399);
    Assert.assertEquals("12345678",ed.getText().toString());
    pause(162); // Repeats at 400, 480 and 560 ms.
    Assert.assertEquals("12345",ed.getText().toString());
    finger(key,MotionEvent.ACTION_UP);
    Assert.assertFalse(key.isPressed());
    pause(900);
    Assert.assertEquals("12345",ed.getText().toString());
    for(int end:new int[]{MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_MOVE}) {
      finger(key,MotionEvent.ACTION_DOWN);
      finger(key,end);
      pause(700);
    }
    Assert.assertEquals("123",ed.getText().toString());
    finger(key,MotionEvent.ACTION_DOWN);
    k.onWindowHidden();
    pause(900);
    Assert.assertEquals("12",ed.getText().toString());
    finger(key,MotionEvent.ACTION_DOWN);
    k.onStartInput(new EditorInfo(),false);
    ed.setText("autre champ");ed.setSelection(ed.length());
    pause(900);
    Assert.assertEquals("autre champ",ed.getText().toString());
    ed.setText("x²+12345");ed.setSelection(ed.length());
    tap(v,"MAT");
    shot(v,"mat33",1176,0);
    key=clickable(v,del);
    finger(key,MotionEvent.ACTION_DOWN);
    pause(481);
    finger(key,MotionEvent.ACTION_UP);
    Assert.assertEquals("x²+12",ed.getText().toString());
    seq(v,"Outils","Dériver","Modifier f(x)");
    Assert.assertNull(find(v,"Effacer"));
    shot(v,"tool33",1176,0);
    key=clickable(v,del);
    finger(key,MotionEvent.ACTION_DOWN);
    pause(481);
    finger(key,MotionEvent.ACTION_UP);
    pause(500);
    Assert.assertNotNull(find(v,"x²│"));
    Assert.assertEquals("x²+12",ed.getText().toString());
    tap(v,del);Assert.assertNotNull(find(v,"x│"));
    finger(key,MotionEvent.ACTION_DOWN);
    tap(v,"Annuler");
    pause(500);
    Assert.assertFalse(key.isPressed());
    Assert.assertEquals("x²+12",ed.getText().toString());
    seq(v,"Fermer","Fraction");
    Assert.assertNull(find(v,"Effacer la ligne"));
    Assert.assertNotNull(clickable(v,del));
    seq(v,"Quitter","³⁄₄");
    Assert.assertNull(find(v,"Effacer la ligne"));
    Assert.assertNotNull(clickable(v,del));
  }
  @Test public void clearAll34() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    final String all="Tout effacer",title="Effacer tout le texte ?";
    for(String tab:new String[]{"MAT+","Grec","123","MAT","ABC"}) {
      tap(v,tab);
      View key=clickable(v,all);
      Assert.assertNotNull(key);
      ViewGroup row=(ViewGroup)key.getParent();
      if(tab.equals("MAT")) {
        Assert.assertSame(clickable(v,"Effacer un caractère"),row.getChildAt(row.getChildCount()-1));
        Assert.assertTrue(row.indexOfChild(key)<row.getChildCount()-1);
      } else {
        Assert.assertSame(((ViewGroup)v).getChildAt(0),row);
      }
      Assert.assertNull(find(v,"Effacer la ligne"));
    }
    shot(v,"abc34",1176,0);
    int height=v.getHeight();
    String multi="avant\nexemple 😊 π\nfin";
    ed.setText(multi);ed.setSelection(4,11);
    tap(v,all);
    Assert.assertNotNull(find(v,title));
    shot(v,"clear34",1176,0);
    Assert.assertEquals(height,v.getHeight());
    Assert.assertEquals(multi,ed.getText().toString());
    tap(v,"Annuler");
    Assert.assertEquals(4,ed.getSelectionStart());Assert.assertEquals(11,ed.getSelectionEnd());
    Assert.assertEquals(multi,ed.getText().toString());
    ClipboardManager clipboard=k.getSystemService(ClipboardManager.class);
    clipboard.setPrimaryClip(ClipData.newPlainText("test","inchangé"));
    seq(v,all,all);
    Assert.assertEquals("",ed.getText().toString());
    Assert.assertEquals("inchangé",clipboard.getPrimaryClip().getItemAt(0).getText().toString());
    String longMessage=multi.repeat(1600);
    for(int pos:new int[]{0,10,longMessage.length()}) {
      ed.setText(longMessage);ed.setSelection(pos);
      seq(v,all,all);
      Assert.assertEquals(0,ed.length());
    }
    seq(v,all,all,"a");
    Assert.assertEquals("a",ed.getText().toString());
    tap(v,all);
    View old=clickable(v,all);
    k.onStartInput(new EditorInfo(),false);
    old.performClick();
    Assert.assertEquals("a",ed.getText().toString());
    tap(v,all);
    k.onWindowHidden();
    Assert.assertNull(find(v,title));
    Assert.assertEquals("a",ed.getText().toString());
    ed.setText("");
    seq(v,"MAT","Fraction","2","x","²",all,"Annuler");
    Assert.assertEquals("(2x²",ed.getText().toString());
    Assert.assertNotNull(find(v,"Numérateur → Dénominateur"));
    seq(v,all,all);
    Assert.assertEquals(0,ed.length());
    Assert.assertNotNull(find(v,"Fraction"));
    seq(v,"³⁄₄","¹","Dénominateur ↓","₂",all,all);
    Assert.assertEquals(0,ed.length());
    seq(v,"x","²","+","1","Outils","Dériver","Modifier f(x)");
    shot(v,"pad34",1176,0);
    seq(v,all,"Annuler");
    Assert.assertNotNull(find(v,"⟦ x²+1 ⟧"));
    tap(v,all);
    Assert.assertNotNull(find(v,"Vider ce champ ?"));
    tap(v,all);
    Assert.assertNotNull(find(v,"│"));
    Assert.assertEquals("x²+1",ed.getText().toString());
    seq(v,"2","OK","Fermer");
    Assert.assertEquals("x²+1",ed.getText().toString());
    // An app without a Select All command can still support surrounding deletion.
    InputConnection fallback=new InputConnectionWrapper(ic,false) {
      @Override public boolean performContextMenuAction(int id) { return false; }
    };
    ReflectionHelpers.setField(k,"mInputConnection",fallback);
    ReflectionHelpers.setField(k,"mStartedInputConnection",fallback);
    ed.setText(multi);ed.setSelection(3,10);
    seq(v,all,all);
    Assert.assertEquals("",ed.getText().toString());
    InputConnection blocked=new InputConnectionWrapper(fallback,false) {
      @Override public boolean deleteSurroundingText(int left,int right) { return false; }
    };
    ReflectionHelpers.setField(k,"mInputConnection",blocked);
    ReflectionHelpers.setField(k,"mStartedInputConnection",blocked);
    ed.setText(multi);ed.setSelection(3,10);
    seq(v,all,all);
    Assert.assertEquals(multi,ed.getText().toString());
    Assert.assertEquals("Impossible de vider ce champ dans cette application.",org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
  }
  static void variant(View v,String base,String choice) {
    Assert.assertTrue(base,clickable(v,base).performLongClick());
    tap(v,choice);
    Assert.assertNull(find(v,"Fermer les variantes"));
  }
  static void touchAt(View v,String label,int action,long start) {
    View key=clickable(v,label);
    Assert.assertNotNull(label,key);
    int[] parent=new int[2],child=new int[2];
    v.getLocationInWindow(parent);key.getLocationInWindow(child);
    MotionEvent e=MotionEvent.obtain(start,android.os.SystemClock.uptimeMillis(),action,
        child[0]-parent[0]+key.getWidth()/2f,child[1]-parent[1]+key.getHeight()/2f,0);
    v.dispatchTouchEvent(e);e.recycle();
  }
  static void touchTap(View v,String label) {
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,label,MotionEvent.ACTION_DOWN,t);pause(50);
    touchAt(v,label,MotionEvent.ACTION_UP,t);pause(80);
  }
  static final String surpriseClose="Fermer la surprise";
  static final String secret="Bravo, tu as trouvé le secret caché !";
  static final String hint="Tu as presque trouvé l’easter egg !\nIl se cache sur une autre touche…";
  @Test public void surprise310() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setText("Texte intact");ed.setSelection(1,6);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"start310",1176,0);
    int height=v.getHeight();
    // O works independently. A real ACTION_UP must leave the surprise visible.
    for(String label:new String[]{"o","f","F","O"}) {
      if(label.equals("F")) {
        tap(v,"Activer le thème Papier");
        Assert.assertTrue(clickable(v,"Majuscules").performLongClick());
        pause(100);
      }
      boolean egg=label.equalsIgnoreCase("o");
      long duration=egg?60000:4000;
      String message=egg?secret:hint;
      View key=clickable(v,label);
      int[] origin=new int[2],pt=new int[2];
      v.getLocationInWindow(origin);key.getLocationInWindow(pt);
      long t=android.os.SystemClock.uptimeMillis();
      touchAt(v,label,MotionEvent.ACTION_DOWN,t);
      pause(800);
      Assert.assertTrue(key.getKeepScreenOn());
      Assert.assertNotNull(find(v,"Fermer les variantes"));
      pause(t+2100-android.os.SystemClock.uptimeMillis());
      Assert.assertTrue(find(v,"Fermer les variantes").isShown());
      if(egg) {
        pause(t+9999-android.os.SystemClock.uptimeMillis());
        Assert.assertTrue(find(v,"Fermer les variantes").isShown());
        Assert.assertNull(find(v,"Maintiens encore 50 s"));
        pause(1);
        Assert.assertFalse(find(v,"Fermer les variantes").isShown());
        Assert.assertNotNull(find(v,"Maintiens encore 50 s"));
        if(label.equals("o")) shot(v,"countdown310",1176,0);
      }
      // Some Android themes can clear the visual press during a layout change.
      if(label.equals("F")) key.setPressed(false);
      // Rendering the countdown may advance the simulated clock by a frame.
      // Measure from the original down event, not from the last idle call.
      pause(t+duration-1-android.os.SystemClock.uptimeMillis());
      Assert.assertEquals(duration-1,android.os.SystemClock.uptimeMillis()-t);
      Assert.assertNull(find(v,surpriseClose));
      if(egg) Assert.assertNotNull(find(v,"Maintiens encore 1 s"));
      else {
        Assert.assertNull(find(v,"Maintiens encore 1 s"));
        Assert.assertTrue(find(v,"Fermer les variantes").isShown());
      }
      pause(1);
      Assert.assertNotNull(label+" should open after "+duration+" ms",find(v,message));
      Assert.assertNull(find(v,egg?hint:secret));
      Assert.assertNull(find(v,"Fermer les variantes"));
      Assert.assertFalse(key.getKeepScreenOn());
      MotionEvent up=MotionEvent.obtain(t,t+duration,MotionEvent.ACTION_UP,
          pt[0]-origin[0]+key.getWidth()/2f,pt[1]-origin[1]+key.getHeight()/2f,0);
      v.dispatchTouchEvent(up);up.recycle();pause(100);
      shot(v,(egg?"egg":"hint")+(Character.isUpperCase(label.charAt(0))?"Light":"Dark")+"310",1176,0);
      Assert.assertEquals(height,v.getHeight());
      Assert.assertNotNull(find(v,message));
      Assert.assertEquals("Texte intact",ed.getText().toString());
      Assert.assertEquals(1,ed.getSelectionStart());Assert.assertEquals(6,ed.getSelectionEnd());
      if(label.equals("o")) touchTap(v,surpriseClose);
      else if(label.equals("O")) k.onWindowHidden();
      else {
        finger(((ViewGroup)v).getChildAt(0),MotionEvent.ACTION_DOWN);
        finger(((ViewGroup)v).getChildAt(0),MotionEvent.ACTION_UP);
        pause(100);
      }
      Assert.assertNull(find(v,surpriseClose));
      Assert.assertSame(key,clickable(v,label));
    }
    Assert.assertNotNull(clickable(v,"Majuscules verrouillées"));
    Assert.assertEquals("Texte intact",ed.getText().toString());
  }
  @Test public void cancelSurprise310() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    pause(150);
    touchTap(v,"f");touchTap(v,"o");
    Assert.assertEquals("fo",ed.getText().toString());
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"f",MotionEvent.ACTION_DOWN,t);pause(t+3999-android.os.SystemClock.uptimeMillis());
    touchAt(v,"f",MotionEvent.ACTION_UP,t);pause(100);
    Assert.assertNull(find(v,hint));
    Assert.assertNull(find(v,"Maintiens encore 1 s"));
    Assert.assertTrue(clickable(v,"ƒ").isShown());
    touchTap(v,"Fermer les variantes");
    Assert.assertEquals("fo",ed.getText().toString());
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"o",MotionEvent.ACTION_DOWN,t);pause(t+59999-android.os.SystemClock.uptimeMillis());
    touchAt(v,"o",MotionEvent.ACTION_UP,t);pause(20);
    Assert.assertNull(find(v,secret));
    Assert.assertFalse(clickable(v,"o").getKeepScreenOn());
    touchTap(v,"œ");
    Assert.assertEquals("foœ",ed.getText().toString());
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"o",MotionEvent.ACTION_DOWN,t);pause(900);
    touchAt(v,"ô",MotionEvent.ACTION_MOVE,t);
    Assert.assertFalse(clickable(v,"o").getKeepScreenOn());
    pause(61000);
    touchAt(v,"ô",MotionEvent.ACTION_UP,t);pause(100);
    Assert.assertEquals("foœô",ed.getText().toString());
    for(String why:new String[]{"cancel","hide","new","move","multi"}) {
      View key=clickable(v,"o");
      t=android.os.SystemClock.uptimeMillis();
      touchAt(v,"o",MotionEvent.ACTION_DOWN,t);pause(10400);
      Assert.assertNotNull(find(v,"Maintiens encore 50 s"));
      Assert.assertTrue(key.getKeepScreenOn());
      if(why.equals("cancel")) touchAt(v,"o",MotionEvent.ACTION_CANCEL,t);
      if(why.equals("hide")) k.onWindowHidden();
      if(why.equals("new")) k.onStartInput(new EditorInfo(),false);
      if(why.equals("move")) {
        touchAt(v,"j",MotionEvent.ACTION_MOVE,t);
        touchAt(v,"o",MotionEvent.ACTION_MOVE,t);
      }
      if(why.equals("multi")) twoFingers(v,t,10400,MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),80);
      Assert.assertFalse(key.getKeepScreenOn());
      Assert.assertNull(find(v,"Maintiens encore 50 s"));
      pause(61000);
      Assert.assertNull(find(v,surpriseClose));
      if(why.equals("move")) touchAt(v,"o",MotionEvent.ACTION_CANCEL,t);
      Assert.assertNull(find(v,"Fermer les variantes"));
    }
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"e",MotionEvent.ACTION_DOWN,t);pause(62000);
    Assert.assertNull(find(v,surpriseClose));
    touchAt(v,"e",MotionEvent.ACTION_UP,t);touchTap(v,"é");
    Assert.assertEquals("foœôé",ed.getText().toString());
  }
  @Test public void drift39() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);pause(150);
    View key=clickable(v,"f");
    long t=android.os.SystemClock.uptimeMillis();
    finger(key,MotionEvent.ACTION_DOWN);
    pause(2300);
    Assert.assertTrue(clickable(v,"ƒ").isShown());
    int slop=ViewConfiguration.get(key.getContext()).getScaledTouchSlop();
    MotionEvent wobble=MotionEvent.obtain(t,t+2300,MotionEvent.ACTION_MOVE,
        key.getWidth()+slop*1.25f,key.getHeight()/2f,0);
    key.dispatchTouchEvent(wobble);wobble.recycle();
    Assert.assertTrue(key.getKeepScreenOn());
    pause(1800);
    Assert.assertNotNull(find(v,hint));
    tap(v,surpriseClose);pause(60);
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"f",MotionEvent.ACTION_DOWN,t);pause(850);
    touchAt(v,"ƒ",MotionEvent.ACTION_MOVE,t);
    Assert.assertTrue(clickable(v,"ƒ").isPressed());
    Assert.assertFalse(key.getKeepScreenOn());
    pause(4000);
    Assert.assertNull(find(v,hint));
    Assert.assertTrue(clickable(v,"ƒ").isShown());
    touchAt(v,"ƒ",MotionEvent.ACTION_UP,t);pause(60);
    Assert.assertNull(find(v,"Fermer les variantes"));
  }
  @Test @Config(qualifiers="w320dp-h568dp-xhdpi") public void smallSurprise39() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);pause(150);
    for(String label:new String[]{"o","f"}) {
      finger(clickable(v,label),MotionEvent.ACTION_DOWN);
      pause(label.equals("o")?10100:2100);
      shot(v,"counter310"+label,640,0);
      pause(label.equals("o")?50000:2000);
      shot(v,"small310"+label,640,0);
      TextView text=(TextView)find(v,label.equals("o")?secret:hint);
      Assert.assertTrue(text.getLayout().getHeight()<=text.getHeight());
      Assert.assertEquals(text.length(),text.getLayout().getLineEnd(text.getLineCount()-1));
      tap(v,surpriseClose);pause(60);
    }
  }
  @Test public void time105() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    tap(v,"MAT");pause(120);shot(v,"time105",1176,0);
    View z=clickable(v,"z"),t=clickable(v,"t");
    Assert.assertSame(z.getParent(),t.getParent());
    Assert.assertEquals(z.getRight(),t.getLeft());
    touchTap(v,"t");seq(v,"²","−","2","Graphe");
    Assert.assertEquals("t²−2",ed.getText().toString());
    Assert.assertNotNull(find(v,"f(t) = t²−2"));shot(v,"timeGraph105",1176,0);
    seq(v,"Tableau de variation","f′(t)");
    Assert.assertNotNull(find(v,"f′(t) = 2t"));shot(v,"timeTable105",1176,0);
    seq(v,"Avec limites","f″(t)");
    Assert.assertNotNull(find(v,"f″(t) = 2"));
    seq(v,"‹ Graphe","Courbes","Aire","Calculer et colorier");
    Assert.assertNotNull(find(v,"Insérer F(t)"));
    seq(v,"Fermer","Retour");ed.setText("");
    seq(v,"Fraction","sin","t",")","Numérateur → Dénominateur","t","Terminer le dénominateur","Graphe");
    Assert.assertEquals("(sin(t))/(t)",ed.getText().toString());
    Assert.assertNotNull(find(v,"f(t) = (sin(t))/(t)"));
    tap(v,"Retour");ed.setText("");
    seq(v,"³⁄₄","ᵗ","Dénominateur ↓","ₜ","₊","₁","Terminé","Graphe");
    Assert.assertEquals("ᵗ⁄ₜ₊₁",ed.getText().toString());
    Assert.assertNotNull(find(v,"f(t) = ᵗ⁄ₜ₊₁"));
    tap(v,"Retour");ed.setText("");
    seq(v,"Outils","Résoudre","Modifier Relation","3","t","=","6","OK","Résoudre");
    Assert.assertNotNull(find(v,"t = 2"));
    tap(v,"Fermer");
    seq(v,"t","²","Outils","Intégrale","Calculer","Copier F(t)");
    Assert.assertEquals("t³/3",k.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString());
  }
  @Test public void bars109() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    pause(100);
    Assert.assertSame(clickable(v,"'").getParent(),clickable(v,"w").getParent());
    Assert.assertTrue(clickable(v,"'").getLeft()<clickable(v,"w").getLeft());
    tap(v,"MAT");pause(120);
    touchTap(v,"(");
    Assert.assertEquals("(",ed.getText().toString());
    ed.setText("");
    variant(v,"(","Fermer les variantes");
    Assert.assertEquals("",ed.getText().toString());
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"(",MotionEvent.ACTION_DOWN,t);pause(810);
    Assert.assertNotNull(clickable(v,"Valeur absolue"));
    Assert.assertNotNull(clickable(v,"Norme"));
    Assert.assertNotNull(clickable(v,"{"));
    shot(v,"bars109",1176,0);
    touchAt(v,"|x|",MotionEvent.ACTION_MOVE,t);
    touchAt(v,"|x|",MotionEvent.ACTION_UP,t);pause(80);
    Assert.assertEquals("||",ed.getText().toString());
    Assert.assertEquals(1,ed.getSelectionStart());
    seq(v,"−","3");
    Assert.assertEquals("|−3|",ed.getText().toString());
    ed.setSelection(ed.length());
    tap(v,"Calculer");
    Assert.assertEquals("|−3| = 3",ed.getText().toString());
    ed.setText("a+b");ed.setSelection(2);
    variant(v,"(","‖x‖");
    Assert.assertEquals(3,ed.getSelectionStart());
    tap(v,"x");
    Assert.assertEquals("a+‖x‖b",ed.getText().toString());
    ed.setText("y=x−2");ed.setSelection(2,5);
    variant(v,"(","|x|");
    Assert.assertEquals("y=|x−2|",ed.getText().toString());
    Assert.assertEquals(ed.length(),ed.getSelectionStart());
    seq(v,"Graphe","Retour");
    ed.setText("");
    tap(v,"Fraction");variant(v,"(","|x|");tap(v,"x");
    ed.setSelection(ed.length());tap(v,"Numérateur → Dénominateur");
    variant(v,"(","‖x‖");tap(v,"t");
    ed.setSelection(ed.length());tap(v,"Terminer le dénominateur");
    Assert.assertEquals("(|x|)/(‖t‖)",ed.getText().toString());
    tap(v,"123");
    Assert.assertTrue(clickable(v,"(").performLongClick());
    Assert.assertNull(clickable(v,"|x|"));
    tap(v,"Fermer les variantes");
  }
  @Test public void membership104() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    tap(v,"MAT");pause(120);
    for(String key:new String[]{"(",")","="}) touchTap(v,key);
    Assert.assertEquals("()=",ed.getText().toString());
    ed.setText("");
    seq(v,"x","Espace");
    for(String[] pair:new String[][]{{"=","∈"},{"(","{"},{")","}"}}) {
      String base=pair[0],target=pair[1];
      long t=android.os.SystemClock.uptimeMillis();
      touchAt(v,base,MotionEvent.ACTION_DOWN,t);pause(810);
      if(base.equals("=")) shot(v,"membership104",1176,0);
      if(base.equals("(")) shot(v,"brace104",1176,0);
      View choice=clickable(v,target),key=clickable(v,base);
      Assert.assertTrue(target,choice.isShown());
      if(!base.equals("=")) {
        int center=key.getLeft()+key.getWidth()/2;
        Assert.assertTrue(target,choice.getLeft()<=center && center<choice.getRight());
      }
      touchAt(v,target,MotionEvent.ACTION_MOVE,t);
      touchAt(v,target,MotionEvent.ACTION_UP,t);pause(60);
      Assert.assertNull(find(v,"Fermer les variantes"));
      if(base.equals("=")) tap(v,"Espace");
      if(base.equals("(")) seq(v,"1",",","Espace","2");
    }
    Assert.assertEquals("x ∈ {1, 2}",ed.getText().toString());
    ed.setText("");
    tap(v,"x");variant(v,"=","∉");variant(v,"(","{");tap(v,"0");variant(v,")","}");
    Assert.assertEquals("x∉{0}",ed.getText().toString());
    ed.setText("");
    tap(v,"Fraction");variant(v,"(","{");tap(v,"1");variant(v,")","}");
    seq(v,"Numérateur → Dénominateur","x");variant(v,"=","∈");
    variant(v,"(","{");tap(v,"2");variant(v,")","}");tap(v,"Terminer le dénominateur");
    Assert.assertEquals("({1})/(x∈{2})",ed.getText().toString());
    ed.setText("");
    seq(v,"MAT+","Algèbre");shot(v,"algebra104",1176,0);
    for(String key:new String[]{"∈","{","ℕ","}","∉","ℝ"}) touchTap(v,key);
    Assert.assertEquals("∈{ℕ}∉ℝ",ed.getText().toString());
    ed.setText("");
    tap(v,"123");variant(v,"=","∉");seq(v,"{","1","}");
    Assert.assertEquals("∉{1}",ed.getText().toString());
    ed.setText("");
    seq(v,"MAT","Outils","Résoudre","Modifier Relation","x");
    variant(v,"=","∉");variant(v,"(","{");tap(v,"0");variant(v,")","}");
    Assert.assertNotNull(find(v,"x∉{0}│"));
    Assert.assertEquals("",ed.getText().toString());
  }
  @Test public void comparisons103() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    final String close="Fermer les variantes";
    tap(v,"MAT");pause(120);
    touchTap(v,"=");
    Assert.assertEquals("=",ed.getText().toString());
    ed.setText("x");ed.setSelection(1);
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"=",MotionEvent.ACTION_DOWN,t);pause(650);
    Assert.assertNull(find(v,close));pause(160);
    shot(v,"comparisons103",1176,0);
    Assert.assertEquals("x",ed.getText().toString());
    for(String mark:new String[]{"≠","<",">","≤","≥","≈","≡"}) {
      Assert.assertTrue(mark,clickable(v,mark).isShown());
    }
    touchAt(v,"≤",MotionEvent.ACTION_MOVE,t);
    touchAt(v,"≤",MotionEvent.ACTION_UP,t);pause(60);
    Assert.assertNull(find(v,close));
    touchTap(v,"3");
    Assert.assertEquals("x≤3",ed.getText().toString());
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"=",MotionEvent.ACTION_DOWN,t);pause(800);
    touchAt(v,"=",MotionEvent.ACTION_UP,t);pause(60);
    touchTap(v,"≠");
    Assert.assertEquals("x≤3≠",ed.getText().toString());
    variant(v,"=",close);
    Assert.assertEquals("x≤3≠",ed.getText().toString());
    ed.setText("");
    seq(v,"Fraction","x");variant(v,"=",">");
    seq(v,"1","Numérateur → Dénominateur","x");variant(v,"=","≥");
    seq(v,"2","Terminer le dénominateur");
    Assert.assertEquals("(x>1)/(x≥2)",ed.getText().toString());
    ed.setText("");
    tap(v,"123");variant(v,"=","<");tap(v,"=");
    Assert.assertEquals("<=",ed.getText().toString());
    ed.setText("");seq(v,"MAT+","Algèbre");
    shot(v,"algebra103",1176,0);
    seq(v,"=","≠","<",">","≤","≥");variant(v,"=","≈");
    Assert.assertEquals("=≠<>≤≥≈",ed.getText().toString());
    ed.setText("");seq(v,"MAT","Outils","Résoudre","Modifier Relation","x");
    variant(v,"=","≠");seq(v,"0","OK","Résoudre");
    Assert.assertNotNull(find(v,"S = ℝ ∖ {0}"));
    Assert.assertEquals("",ed.getText().toString());
  }
  @Test public void punctuation101() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    ViewGroup v=(ViewGroup)k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    pause(150);
    final String close="Fermer les variantes";
    for(String tab:new String[]{"123","Grec","MAT+","ABC"}) {
      tap(v,tab);pause(100);
      Assert.assertEquals(tab,tab.equals("ABC")||tab.equals("Grec")?6:7,v.getChildCount());
      Assert.assertSame(clickable(v,"Effacer un caractère").getParent(),clickable(v,".").getParent());
      for(String mark:new String[]{",","?","!",";",":","’"}) Assert.assertNull(clickable(v,mark));
      touchTap(v,".");
      Assert.assertEquals(".",ed.getText().toString());
      long t=android.os.SystemClock.uptimeMillis();
      touchAt(v,".",MotionEvent.ACTION_DOWN,t);pause(650);
      Assert.assertNull(find(v,close));pause(160);
      for(String mark:new String[]{",","?","!",";",":","’","…","·","•"}) {
        Assert.assertTrue(mark,clickable(v,mark).isShown());
      }
      touchAt(v,"!",MotionEvent.ACTION_MOVE,t);
      touchAt(v,"!",MotionEvent.ACTION_UP,t);pause(60);
      Assert.assertNull(find(v,close));
      Assert.assertEquals(".!",ed.getText().toString());
      ed.setText("");
    }
    shot(v,"keyboard101",1176,0);
    int h=v.getHeight();
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,".",MotionEvent.ACTION_DOWN,t);pause(810);
    touchAt(v,".",MotionEvent.ACTION_UP,t);pause(80);
    Assert.assertEquals("",ed.getText().toString());
    shot(v,"marks101",1176,0);
    Assert.assertEquals(h,v.getHeight());
    touchTap(v,";");
    Assert.assertEquals(";",ed.getText().toString());
    Assert.assertNull(find(v,close));
    Assert.assertTrue(clickable(v,".").performLongClick());pause(60);
    touchTap(v,"Entrée");pause(60);
    Assert.assertNull(find(v,close));
    Assert.assertEquals(";",ed.getText().toString());
    touchTap(v,"Espace");
    Assert.assertEquals("; ",ed.getText().toString());
  }
  static void layoutPanel(View v,int width) {
    v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
              View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
    v.layout(0,0,width,v.getMeasuredHeight());
  }
  static WindowInsets navigation(int left,int right,int bottom,int gesture) {
    return new WindowInsets.Builder()
      .setInsets(WindowInsets.Type.navigationBars(),Insets.of(left,0,right,bottom))
      .setInsets(WindowInsets.Type.mandatorySystemGestures(),Insets.of(0,0,0,gesture))
      .setInsets(WindowInsets.Type.ime(),Insets.of(0,0,0,1080)).build();
  }
  @Test @Config(sdk={34,35}) public void spaceAboveNavigation101() {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    pause(150);
    v.dispatchApplyWindowInsets(navigation(0,0,0,0));
    int base=v.getPaddingBottom(), side=v.getPaddingLeft();
    Assert.assertEquals(Math.round(5*k.getResources().getDisplayMetrics().density),base);
    for(int[] bars:new int[][]{{0,0,144,72},{0,0,72,72},{0,0,0,66},{0,144,0,0},{144,0,0,0},{0,0,0,0}}) {
      WindowInsets insets=navigation(bars[0],bars[1],bars[2],bars[3]);
      int nav=Math.max(bars[2],bars[3]);
      v.dispatchApplyWindowInsets(insets);
      v.dispatchApplyWindowInsets(insets);
      for(String tab:new String[]{"ABC","123","MAT","Fraction","MAT+","Grec"}) {
        tap(v,tab);
        layoutPanel(v,1176);
        Assert.assertEquals(base+nav,v.getPaddingBottom());
        Assert.assertEquals(side+bars[0],v.getPaddingLeft());
        Assert.assertEquals(side+bars[1],v.getPaddingRight());
        View space=clickable(v,"Espace"),row=(View)space.getParent();
        Assert.assertEquals(v.getHeight()-base-nav,row.getTop()+space.getBottom());
        Assert.assertEquals(5.0*row.getWidth()/7,space.getWidth(),2);
        Assert.assertEquals(space.getHeight(),clickable(v,"Entrée").getHeight());
        Assert.assertEquals(v.getHeight()-base-nav,row.getTop()+clickable(v,"Entrée").getBottom());
        if(tab.equals("ABC")) checkLetterWidths(v,false);
        // Touch both ends of the enlarged area, down to its last usable pixel.
        for(int y:new int[]{row.getTop()+2,v.getHeight()-base-nav-1}) {
          long t=android.os.SystemClock.uptimeMillis();
          for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}) {
            MotionEvent e=MotionEvent.obtain(t,t,action,row.getLeft()+row.getWidth()/2f,y,0);
            Assert.assertTrue(v.dispatchTouchEvent(e));e.recycle();
          }
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        // Fraction itself inserts a delimiter on entry.
        Assert.assertTrue(tab,ed.getText().toString().endsWith("  "));
        ed.setText("");
      }
    }
  }
  static void checkLetterWidths(View v,boolean caps) {
    String top=caps?"AZERTYUIOP":"azertyuiop";
    String second=caps?"QSDFGHJKLM":"qsdfghjklm";
    for(int i=0;i<10;i++) {
      View a=clickable(v,top.substring(i,i+1)),b=clickable(v,second.substring(i,i+1));
      Assert.assertEquals(10,((ViewGroup)b.getParent()).getChildCount());
      Assert.assertTrue(b.getWidth()>0);
      Assert.assertEquals(a.getLeft(),b.getLeft());
      Assert.assertEquals(a.getWidth(),b.getWidth());
    }
    String bottom=caps?"'WXCVBN.":"'wxcvbn.";
    ViewGroup row=(ViewGroup)clickable(v,"'").getParent();
    Assert.assertEquals(bottom.length()+2,row.getChildCount());
    Assert.assertSame(clickable(v,"Majuscules"),row.getChildAt(0));
    for(int i=0;i<bottom.length();i++) {
      View key=clickable(v,bottom.substring(i,i+1));
      Assert.assertSame(key,row.getChildAt(i+1));
      Assert.assertEquals(row.getChildAt(i).getRight(),key.getLeft());
      Assert.assertEquals(row.getChildAt(1).getWidth(),key.getWidth(),1);
    }
    Assert.assertSame(clickable(v,"Effacer un caractère"),row.getChildAt(row.getChildCount()-1));
  }
  @Test public void enter102() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    int[] returns={0};
    InputConnection ic=new InputConnectionWrapper(ed.onCreateInputConnection(new EditorInfo()),false) {
      @Override public boolean sendKeyEvent(KeyEvent event) {
        if(event.getKeyCode()==KeyEvent.KEYCODE_ENTER && event.getAction()==KeyEvent.ACTION_DOWN) returns[0]++;
        return ed.dispatchKeyEvent(event);
      }
    };
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    int n=0;
    for(String mode:new String[]{"MAT","Fraction","Quitter","³⁄₄","Dénominateur ↓","Terminé","MAT+","Géométrie","Analyse","Grec","123","ABC"}) {
      tap(v,mode);
      shot(v,"position102_"+(n++),1176,0);
      View del=clickable(v,"Effacer un caractère"),enter=clickable(v,"Entrée"),space=clickable(v,"Espace");
      int[] top=new int[2],below=new int[2];
      del.getLocationInWindow(top);enter.getLocationInWindow(below);
      Assert.assertEquals(mode,top[1]+del.getHeight(),below[1]);
      Assert.assertEquals(mode,top[0],below[0],2);
      Assert.assertEquals(mode,del.getWidth(),enter.getWidth(),2);
      Assert.assertTrue(mode,del.getWidth()>=130);
      Assert.assertTrue(mode,space.getHeight()>=del.getHeight()*1.20f);
      Assert.assertSame(mode,space.getParent(),enter.getParent());
      Assert.assertEquals(mode,space.getRight(),enter.getLeft());
      Assert.assertEquals(mode,clickable(v,"Flèche gauche").getRight(),clickable(v,"Flèche droite").getLeft());
      Assert.assertEquals(mode,clickable(v,"Flèche droite").getRight(),space.getLeft());
      Assert.assertEquals(mode,space.getLeft(),((View)space.getParent()).getWidth()-space.getRight(),2);
    }
    checkLetterWidths(v,false);
    ed.setText(""); // Opening both fraction pads above inserted delimiters.
    touchTap(v,"n");touchTap(v,"'");touchTap(v,"w");
    Assert.assertEquals("n'w",ed.getText().toString());
    variant(v,"'","’");
    Assert.assertEquals("n'w’",ed.getText().toString());
    ed.setText("");
    touchTap(v,"Majuscules");checkLetterWidths(v,true);
    touchTap(v,"'");touchTap(v,"W");touchTap(v,"n");
    Assert.assertEquals("'Wn",ed.getText().toString());
    // ArrowKeyMovementMethod needs the host editor's text layout to move the cursor.
    FrameLayout editorHost=new FrameLayout(host);
    editorHost.addView(ed,ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    ed.setText("abc");layoutPanel(editorHost,1176);ed.setSelection(2);
    Assert.assertNotNull(ed.getLayout());
    touchTap(v,"Flèche gauche");
    Assert.assertEquals(1,ed.getSelectionStart());
    touchTap(v,"Flèche droite");
    Assert.assertEquals(2,ed.getSelectionStart());
    touchTap(v,"Espace");
    Assert.assertEquals("ab c",ed.getText().toString());
    Assert.assertEquals(0,returns[0]);
    ed.setText("abc");ed.setSelection(3);
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"Effacer un caractère",MotionEvent.ACTION_DOWN,t);
    touchAt(v,"Entrée",MotionEvent.ACTION_MOVE,t);pause(700);
    touchAt(v,"Entrée",MotionEvent.ACTION_UP,t);pause(60);
    Assert.assertEquals("ab",ed.getText().toString());
    Assert.assertEquals(0,returns[0]);
    touchTap(v,"Entrée");
    Assert.assertEquals(1,returns[0]);
    ed.setText("");
    touchTap(v,"Majuscules");touchTap(v,"A");touchTap(v,"b");
    Assert.assertEquals("Ab",ed.getText().toString());
    touchTap(v,"Majuscules");
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"E",MotionEvent.ACTION_DOWN,t);pause(810);
    touchAt(v,"É",MotionEvent.ACTION_MOVE,t);
    touchAt(v,"É",MotionEvent.ACTION_UP,t);pause(60);
    Assert.assertEquals("AbÉ",ed.getText().toString());
    Assert.assertNotNull(clickable(v,"e"));
  }
  @Test public void arobase311() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    pause(150);
    touchTap(v,"a");
    Assert.assertEquals("a",ed.getText().toString());
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"a",MotionEvent.ACTION_DOWN,t);pause(650);
    Assert.assertNull(clickable(v,"@"));pause(160);
    shot(v,"arobase311",1176,0);
    View at=clickable(v,"@"),a=clickable(v,"a");
    Assert.assertNotNull(at);
    int[] ac=new int[2],symbol=new int[2];
    at.getLocationInWindow(symbol);a.getLocationInWindow(ac);
    Assert.assertEquals(ac[1],symbol[1]+at.getHeight());
    Assert.assertTrue(ac[0]+a.getWidth()/2>=symbol[0] && ac[0]+a.getWidth()/2<symbol[0]+at.getWidth());
    for(String ch:new String[]{"à","â","ä","æ","á","ã","å"}) Assert.assertTrue(clickable(v,ch).isShown());
    touchAt(v,"@",MotionEvent.ACTION_MOVE,t);
    Assert.assertTrue(at.isPressed());
    touchAt(v,"@",MotionEvent.ACTION_UP,t);pause(80);
    Assert.assertEquals("a@",ed.getText().toString());
    Assert.assertNull(clickable(v,"@"));
    touchTap(v,"Majuscules");
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"A",MotionEvent.ACTION_DOWN,t);pause(810);
    touchAt(v,"A",MotionEvent.ACTION_UP,t);pause(90);
    shot(v,"arobaseCaps311",1176,0);
    Assert.assertEquals("a@",ed.getText().toString());
    touchTap(v,"@");
    Assert.assertEquals("a@@",ed.getText().toString());
    variant(v,"A","À");variant(v,"a","æ");variant(v,"q","@");
    seq(v,"123","@");
    Assert.assertEquals("a@@Àæ@@",ed.getText().toString());
  }
  @Test public void variants37() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=new InputConnectionWrapper(ed.onCreateInputConnection(new EditorInfo()),false) {
      @Override public boolean sendKeyEvent(KeyEvent event) { return ed.dispatchKeyEvent(event); }
    };
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"layout37",1176,0);
    int height=v.getHeight();
    final String close="Fermer les variantes";
    touchTap(v,"e");pause(800);
    Assert.assertEquals("e",ed.getText().toString());
    Assert.assertNull(find(v,close));
    long t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"e",MotionEvent.ACTION_DOWN,t);pause(650);
    Assert.assertNull(find(v,close));pause(160);
    shot(v,"accent37",1176,0);
    Assert.assertEquals(height,v.getHeight());
    for(String ch:new String[]{"é","è","ê","ë"}) Assert.assertNotNull(clickable(v,ch));
    touchAt(v,"e",MotionEvent.ACTION_UP,t);pause(70);
    Assert.assertEquals("e",ed.getText().toString());
    touchTap(v,"è");
    Assert.assertEquals("eè",ed.getText().toString());
    Assert.assertNull(find(v,close));
    Assert.assertTrue(clickable(v,"3").isShown());
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"c",MotionEvent.ACTION_DOWN,t);pause(810);
    touchAt(v,"ç",MotionEvent.ACTION_MOVE,t);
    Assert.assertTrue(clickable(v,"ç").isPressed());
    touchAt(v,"ç",MotionEvent.ACTION_UP,t);pause(60);
    Assert.assertEquals("eèç",ed.getText().toString());
    Assert.assertNull(find(v,close));
    // Both an explicit dismissal and a tap outside consume the gesture.
    for(String target:new String[]{close,"Entrée","Effacer un caractère","Tout effacer"}) {
      Assert.assertTrue(clickable(v,"a").performLongClick());pause(60);
      touchTap(v,target);
      Assert.assertNull(find(v,close));
      Assert.assertNull(find(v,"Effacer tout le texte ?"));
      Assert.assertEquals("eèç",ed.getText().toString());
    }
    t=android.os.SystemClock.uptimeMillis();
    touchAt(v,"e",MotionEvent.ACTION_DOWN,t);pause(820);
    touchAt(v,"e",MotionEvent.ACTION_CANCEL,t);pause(60);
    Assert.assertNull(find(v,close));
    finger(clickable(v,"o"),MotionEvent.ACTION_DOWN);
    k.onWindowHidden();pause(900);
    Assert.assertNull(find(v,close));
    Assert.assertEquals("eèç",ed.getText().toString());
    variant(v,"o","œ");variant(v,"a","æ");variant(v,"y","ÿ");variant(v,".","…");
    tap(v,"123");variant(v,"2","²");variant(v,"€","£");
    tap(v,"Grec");variant(v,"α","ά");
    Assert.assertEquals("eèçœæÿ…²£ά",ed.getText().toString());
    seq(v,"ABC","Activer le thème Papier","Majuscules");
    Assert.assertTrue(clickable(v,"E").performLongClick());
    shot(v,"accentCaps37",1176,0);
    tap(v,"É");Assert.assertNotNull(clickable(v,"e"));
    seq(v,"MAT","Outils","Saisie","Symboles","Chercher par nom…");
    variant(v,"E","É");variant(v,"e","ê");
    Assert.assertNotNull(find(v,"Éê│"));
    Assert.assertEquals("eèçœæÿ…²£άÉ",ed.getText().toString());
  }
  @Test public void shift35() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();
    host.setContentView(v);
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    final String shift="Majuscules",locked="Majuscules verrouillées";
    shot(v,"lower35",1176,0);
    View key=clickable(v,shift);
    Assert.assertTrue(key.isLongClickable());
    finger(key,MotionEvent.ACTION_DOWN);
    pause(40);
    finger(key,MotionEvent.ACTION_UP);
    pause(75);
    Assert.assertNull(find(v,locked));
    Assert.assertTrue(clickable(v,shift).isSelected());
    shot(v,"once35",1176,0);
    variant(v,"E","É");tap(v,"t");variant(v,"e","é");tap(v,"Espace");
    Assert.assertEquals("Été ",ed.getText().toString());
    shot(v,"lowerAgain35",1176,0);
    key=clickable(v,shift);
    // Exercise Android's gesture recognizer, including releasing after the redraw.
    int[] parent=new int[2], child=new int[2];
    v.getLocationInWindow(parent);key.getLocationInWindow(child);
    float x=child[0]-parent[0]+key.getWidth()/2f,y=child[1]-parent[1]+key.getHeight()/2f;
    long start=android.os.SystemClock.uptimeMillis();
    MotionEvent down=MotionEvent.obtain(start,start,MotionEvent.ACTION_DOWN,x,y,0);
    Assert.assertTrue(v.dispatchTouchEvent(down));down.recycle();
    pause(ViewConfiguration.getLongPressTimeout()+200);
    Assert.assertNotNull("Hold should enable caps lock",clickable(v,locked));
    MotionEvent up=MotionEvent.obtain(start,android.os.SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,x,y,0);
    v.dispatchTouchEvent(up);up.recycle();pause(100);
    Assert.assertNotNull("Release should not unlock",clickable(v,locked));
    shot(v,"locked35",1176,0);
    variant(v,"C","Ç");seq(v,"A","Espace","V","A",".","123","1","ABC");
    variant(v,"O","Œ");variant(v,"E","É");seq(v,"MAT","ABC","T");
    Assert.assertEquals("Été ÇA VA.1ŒÉT",ed.getText().toString());
    k.onStartInput(new EditorInfo(),true);
    Assert.assertNotNull(clickable(v,locked));
    variant(v,"E","É");seq(v,locked,"a","b");
    Assert.assertEquals("Été ÇA VA.1ŒÉTÉab",ed.getText().toString());
    // Locking also works after a short press and on alternate letters.
    tap(v,shift);
    Assert.assertTrue(clickable(v,shift).performLongClick());
    variant(v,"E","Ë");variant(v,"I","Ï");seq(v,"123","ABC","A","Activer le thème Papier");
    Assert.assertTrue(clickable(v,locked).isSelected());
    shot(v,"lockedPaper35",1176,0);
    Assert.assertTrue(ed.getText().toString().endsWith("ËÏA"));
    k.onStartInput(new EditorInfo(),false);
    Assert.assertNotNull(clickable(v,"a"));
    Assert.assertNull(find(v,locked));
    seq(v,"MAT","Outils","Saisie","Symboles","Chercher par nom…");
    Assert.assertTrue(clickable(v,shift).performLongClick());
    seq(v,"A","L","P","H","A");
    Assert.assertNotNull(find(v,"ALPHA│"));
    shot(v,"lockedTool35",1176,0);
    seq(v,locked,"b");
    Assert.assertNotNull(find(v,"ALPHAb│"));
    Assert.assertTrue(ed.getText().toString().endsWith("ËÏA"));
  }
  @Test public void keys() throws Exception {
    Keyboard k=Robolectric.buildService(Keyboard.class).create().get();
    View v=k.onCreateInputView();
    android.app.Activity host=Robolectric.buildActivity(android.app.Activity.class).setup().get();host.setContentView(v);org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
    EditText ed=new EditText(host);ed.setSingleLine(false);
    InputConnection ic=ed.onCreateInputConnection(new EditorInfo());
    ReflectionHelpers.setField(k,"mInputConnection",ic);
    ReflectionHelpers.setField(k,"mStartedInputConnection",ic);
    shot(v,"abc",1176,0);
    seq(v,"Majuscules","A");variant(v,"e","é");seq(v,"Espace","b");
    Assert.assertEquals("Aé b",ed.getText().toString());
    ed.setText("");
    tap(v,"MAT");shot(v,"mat",1176,0);
    for(String key:new String[]{"x","²","+","y","²","=","z","²"}) tap(v,key);
    Assert.assertEquals("x²+y²=z²",ed.getText().toString());
    ed.setText("");
    for(String key:new String[]{"2","³","+","1","Calculer"}) tap(v,key);
    Assert.assertEquals("2³+1 = 9",ed.getText().toString());
    ed.setText("");tap(v,"x");tap(v,"²");tap(v,"−");tap(v,"2");tap(v,"Graphe");
    shot(v,"parabola",1176,0);
    Assert.assertNotNull(find(v,"f(x) = x²−2"));
    GraphView plot=(GraphView)((ViewGroup)v).getChildAt(2);
    double z=ReflectionHelpers.getField(plot,"zoom");
    tap(v,"Zoomer");
    Assert.assertEquals(2*z,(double)ReflectionHelpers.getField(plot,"zoom"),1e-8);
    tap(v,"Tableau de variation");
    shot(v,"squaretable",1176,0);
    tap(v,"f′(x)");Assert.assertNotNull(find(v,"f′(x) = 2x"));
    tap(v,"f″(x)");Assert.assertNotNull(find(v,"f″(x) = 2"));
    shot(v,"square2",1176,0);
    tap(v,"‹ Graphe"); Assert.assertSame(plot,((ViewGroup)v).getChildAt(2));
    Assert.assertEquals(2*z,(double)ReflectionHelpers.getField(plot,"zoom"),1e-8);
    tap(v,"Dézoomer"); tap(v,"Recentrer");
    Assert.assertEquals(z,(double)ReflectionHelpers.getField(plot,"zoom"),1e-8);
    long t=android.os.SystemClock.uptimeMillis();
    plot.dispatchTouchEvent(MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,730f,245f,0));
    plot.dispatchTouchEvent(MotionEvent.obtain(t,t+50,MotionEvent.ACTION_UP,730f,245f,0));
    Assert.assertNotNull(ReflectionHelpers.getField(plot,"probe"));
    shot(v,"coordinates",1176,0);
    plot.dispatchTouchEvent(MotionEvent.obtain(t,t+60,MotionEvent.ACTION_DOWN,450f,220f,0));
    plot.dispatchTouchEvent(MotionEvent.obtain(t,t+100,MotionEvent.ACTION_MOVE,300f,220f,0));
    plot.dispatchTouchEvent(MotionEvent.obtain(t,t+150,MotionEvent.ACTION_UP,300f,220f,0));
    Assert.assertTrue((double)ReflectionHelpers.getField(plot,"centerX")>0.0);
    tap(v,"Recentrer");
    plot.dispatchTouchEvent(MotionEvent.obtain(t+200,t+200,MotionEvent.ACTION_DOWN,350f,245f,0));
    twoFingers(plot,t+200,10,MotionEvent.ACTION_POINTER_DOWN | (1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),150);
    twoFingers(plot,t+200,30,MotionEvent.ACTION_MOVE,230);
    twoFingers(plot,t+200,60,MotionEvent.ACTION_MOVE,300);
    twoFingers(plot,t+200,80,MotionEvent.ACTION_MOVE,400);
    twoFingers(plot,t+200,100,MotionEvent.ACTION_POINTER_UP | (1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),400);
    plot.dispatchTouchEvent(MotionEvent.obtain(t+200,t+310,MotionEvent.ACTION_UP,100f,245f,0));
    Assert.assertTrue((double)ReflectionHelpers.getField(plot,"zoom")>1.0);
    tap(v,"Recentrer");
    tap(v,"Ajuster la hauteur du graphe");
    Assert.assertTrue((double)ReflectionHelpers.getField(plot,"vertical")<1.0);
    shot(v,"fit",1176,0);
    tap(v,"Courbes");tap(v,"1/x");shot(v,"reciprocal",1176,0);
    tap(v,"Tableau de variation");tap(v,"Avec limites");shot(v,"poleLimits",1176,0);
    View poleGrid=((ViewGroup)((ViewGroup)v).getChildAt(4)).getChildAt(0);
    String desc=poleGrid.getContentDescription().toString();
    Assert.assertTrue(desc,desc.contains("Valeur interdite en 0") && desc.contains("fin −∞") && desc.contains("début +∞"));
    tap(v,"f′(x)");shot(v,"poleLimits1",1176,0);
    tap(v,"f″(x)");shot(v,"poleLimits2",1176,0);
    tap(v,"Masquer les limites");Assert.assertNotNull(find(v,"Avec limites"));tap(v,"‹ Graphe");
    tap(v,"Courbes");tap(v,"sin(x)");shot(v,"sin",1176,0);
    tap(v,"RAD");shot(v,"degrees",1176,0); tap(v,"DEG");tap(v,"Ajuster la hauteur du graphe");shot(v,"fitSin",1176,0);tap(v,"Retour");
    Assert.assertEquals("x²−2",ed.getText().toString());
    ed.setText("x³−3x");ed.setSelection(ed.length());tap(v,"Graphe");shot(v,"cubegraph",1176,0);
    tap(v,"Tableau de variation");shot(v,"cubetable",1176,0);
    tap(v,"Avec limites");shot(v,"cubeLimits",1176,0);tap(v,"Masquer les limites");
    tap(v,"f′(x)");shot(v,"cubed1",1176,0);
    tap(v,"f″(x)");shot(v,"cubed2",1176,0);
    tap(v,"‹ Graphe");tap(v,"Retour");Assert.assertEquals("x³−3x",ed.getText().toString());
    ed.setText("1/√(x)");ed.setSelection(ed.length());tap(v,"Graphe");
    tap(v,"Tableau de variation");shot(v,"roottable",1176,0);
    tap(v,"Avec limites");shot(v,"rootLimits",1176,0);tap(v,"Masquer les limites");
    tap(v,"f″(x)");shot(v,"rootd2",1176,0);tap(v,"‹ Graphe");tap(v,"Retour");
    ed.setText("");
    for(String key:new String[]{"Fraction","2","x","²","Numérateur → Dénominateur","3","×","Terminer le dénominateur","Graphe"}) tap(v,key);
    Assert.assertEquals("(2x²)/(3×)",ed.getText().toString());
    Assert.assertNotNull(find(v,"f(x) = (2x²)/(3x)"));
    shot(v,"suggestX",1176,0);
    tap(v,"Retour");Assert.assertNotNull(find(v,"Graphe"));
    tap(v,"Graphe");tap(v,"Tracer avec x");shot(v,"ratioX",1176,0);
    Assert.assertNotNull(find(v,"f(x) = (2x²)/(3x)"));
    tap(v,"Tableau de variation");shot(v,"ratioTable",1176,0);
    tap(v,"Avec limites");shot(v,"ratioLimits",1176,0);tap(v,"f′(x)");shot(v,"ratioLimits1",1176,0);
    tap(v,"Masquer les limites");
    tap(v,"f′(x)");Assert.assertNotNull(find(v,"f′(x) = 2/3"));shot(v,"ratioD1",1176,0);
    tap(v,"f″(x)");Assert.assertNotNull(find(v,"f″(x) = 0"));shot(v,"ratioD2",1176,0);
    tap(v,"‹ Graphe");tap(v,"Retour");
    Assert.assertEquals("(2x²)/(3×)",ed.getText().toString());
    ed.setText("(2x²)/(3x)");ed.setSelection(ed.length());tap(v,"Graphe");Assert.assertNotNull(find(v,"Tableau de variation"));tap(v,"Retour");
    ed.setText("(2x²)/(3×x)");ed.setSelection(ed.length());tap(v,"Graphe");Assert.assertNotNull(find(v,"f(x) = (2x²)/(3×x)"));tap(v,"Retour");
    ed.setText("Je trace √(x)");ed.setSelection(9,13);tap(v,"Graphe");
    Assert.assertNotNull(find(v,"f(x) = √(x)"));shot(v,"root",1176,0);tap(v,"Retour");
    ed.setText("");tap(v,"Fraction"); shot(v,"frac",1176,0);
    for(String key:new String[]{"cos","x",")","Numérateur → Dénominateur","x²","+","1","Terminer le dénominateur"}) tap(v,key);
    Assert.assertEquals("(cos(x))/(x²+1)",ed.getText().toString());
    ed.setText("");tap(v,"MAT+");
    for(String name:new String[]{"Algèbre","Géométrie","Analyse"}) {
      tap(v,name);
      ViewGroup tabs=(ViewGroup)((ViewGroup)v).getChildAt(1);
      Assert.assertEquals(3,tabs.getChildCount());
      for(String tab:new String[]{"Algèbre","Géométrie","Analyse"}) {
        Assert.assertEquals(name.equals(tab),clickable(tabs,tab).isSelected());
      }
      for(String removed:new String[]{"Maths","Physique","Chimie","Optique","Écriture","Matrices","Probabilités","Unités","Favoris MAT+"}) {
        Assert.assertNull(removed,find(v,removed));
      }
      Assert.assertEquals(7,((ViewGroup)v).getChildCount());
      if(name.equals("Algèbre")) { shot(v,"algebra36",1176,0);tap(v,"√"); }
      if(name.equals("Géométrie")) { shot(v,"geometry36",1176,0);tap(v,"πr²"); }
      if(name.equals("Analyse")) { shot(v,"analysisOnly36",1176,0);tap(v,"∫"); }
    }
    Assert.assertEquals("√πr²∫",ed.getText().toString());
    Assert.assertTrue(clickable(v,"∫").performLongClick());
    Assert.assertEquals("√πr²∫",ed.getText().toString());
    seq(v,"MAT","Outils","Saisie","Favoris","∫","MAT+");
    Assert.assertTrue(clickable(v,"Analyse").isSelected());
    tap(v,"Grec"); shot(v,"grec",1176,0); tap(v,"Ω".toLowerCase(java.util.Locale.ROOT));
    Assert.assertEquals("√πr²∫∫ω",ed.getText().toString());
    tap(v,"Activer le thème Papier");
    tap(v,"123"); shot(v,"numbers",1176,0);
    tap(v,"ABC"); shot(v,"paper",1176,0);tap(v,"MAT"); shot(v,"matpaper",1176,0); ed.setText(""); tap(v,"Graphe");shot(v,"papergraph",1176,0);tap(v,"Tableau de variation");shot(v,"papertable",1176,0);
    tap(v,"‹ Graphe");tap(v,"Courbes");tap(v,"1/x");tap(v,"Tableau de variation");tap(v,"Avec limites");shot(v,"paperPole",1176,0);
  }
}
