package app.morphe.extension.boost;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Picture;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Bottom bar tabs are separate Activities in Boost, so a window animation would carry the floating
 * bar away with the page. Instead the switch has no window animation: the new page slides in beside
 * a picture of the old one while the bar stays put. Dragging along the bar moves a glass lens that
 * opens the tab it is released over.
 */
public final class BottomTabs {
    private BottomTabs() { }

    /** Boost's own tab numbers (ij0.r1 maps menu items back to them), verified in 1.14.5. */
    private static final String[] ITEMS={"item_home","item_search","item_subs","item_inbox","item_profile"};
    private static final int EXPIRY_MS=4000,GAP_MS=20,GLIDE_MS=90;

    private static final class Pending {
        WeakReference<Activity> source;
        int from,to;
        Shot snapshot;
        boolean armed,lens;
        long time;
    }
    private static Pending pending;
    private static boolean installed;
    private static Field current;
    private static Method menu;
    private static final WeakHashMap<Activity,Lens> LENSES=new WeakHashMap<>();

    /** Either part of the patch is on: the page slide, or dragging along the bar. */
    static boolean enabled(Context context){return slides(context) || drags(context);}
    /** Pages slide sideways when the tab changes. Off, they switch at once. */
    static boolean slides(Context context){
        return Features.tabs() && Motion.enabled() && SurfaceSettingsActivity.enabled(context,"tab_slide");
    }
    /** Dragging along the bar moves the glass bubble and switches tabs on the way. */
    static boolean drags(Context context){
        return Features.tabs() && SurfaceSettingsActivity.enabled(context,"tab_drag");
    }
    private static boolean switchesWhileDragging(Context context){
        return Build.VERSION.SDK_INT>=30 && SurfaceSettingsActivity.enabled(context,"tab_drag_live");
    }

    /** Runs first in ij0.u1, before Boost leaves for the chosen tab. */
    public static void select(Activity activity,int target){
        Pending touched=pending;
        // A switch started from the bar itself is already prepared.
        if(touched!=null && touched.source.get()==activity && SystemClock.uptimeMillis()-touched.time<1000)return;
        pending=null;
        try{
            if(!slides(activity))return;
            install(activity);
            View nav=nav(activity);if(nav==null)return;
            int from=position(nav,tab(activity)),to=position(nav,target);
            if(from<0 || to<0 || from==to)return;
            Pending next=prepare(activity,nav,from,to);
            next.time=SystemClock.uptimeMillis();
            // Boost may stop for a login prompt instead of switching; then nothing is armed.
            nav.post(()->{if(pending==next && !next.armed)pending=null;});
        }catch(RuntimeException error){pending=null;}
    }

    private static Pending prepare(Activity activity,View nav,int from,int to){
        Lens lens=LENSES.get(activity);
        Pending next=new Pending();
        next.source=new WeakReference<>(activity);next.from=from;next.to=to;next.lens=lens!=null && lens.dragged;
        // The picture is taken without the lens, which keeps moving on the old page meanwhile.
        float size=lens==null ? 0:lens.size;
        if(lens!=null)lens.size=0;
        next.snapshot=slides(activity) ? capture(activity,nav,from):null;
        if(lens!=null){lens.size=size;lens.invalidateSelf();}
        pending=next;
        return next;
    }

    /**
     * A switch started by touching the bar. Patcheddit can route the tabs itself, without Boost's
     * switch method, so this is prepared and armed before either router runs.
     */
    static void touched(Activity activity,View nav,int from,int to){
        if(from<0 || to<0 || from==to)return;
        try{
            install(activity);
            Pending next=prepare(activity,nav,from,to);
            next.armed=true;next.time=SystemClock.uptimeMillis();
            if(Build.VERSION.SDK_INT>=34)Api34.still(activity,true);
        }catch(RuntimeException error){pending=null;}
    }

    /** From Android 14 an Activity can ask in advance for its next open and close to be still. */
    private static final class Api34 {
        static void still(Activity activity,boolean on){
            if(on){
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN,0,0);
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,0,0);
            }else{
                activity.clearOverrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN);
                activity.clearOverrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE);
            }
        }
    }

    /** Replaces Boost's fade after a tab starts. Elsewhere the native transition is kept. */
    public static void transition(Activity activity,int enter,int exit){
        if(arm(activity))activity.overridePendingTransition(0,0);
        else activity.overridePendingTransition(enter,exit);
    }

    public static void finish(Activity activity){
        Hold live=hold;
        // The screen holding the drag cannot close until the finger lifts, or the drag would end.
        if(live!=null && !live.done && live.holder.get()==activity){live.finishHolder=true;arm(activity);return;}
        activity.finish();
        if(arm(activity))activity.overridePendingTransition(0,0);
    }

    private static boolean arm(Activity activity){
        Pending next=pending;
        if(next==null || next.source.get()!=activity)return false;
        next.armed=true;next.time=SystemClock.uptimeMillis();return true;
    }

    private static void install(Activity activity){
        if(installed)return;
        installed=true;
        activity.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
            @Override public void onActivityResumed(Activity resumed){
                if(Build.VERSION.SDK_INT>=34)Api34.still(resumed,false);
                Pending next=pending;
                if(next!=null && next.armed && next.source.get()!=resumed){
                    pending=null;
                    if(SystemClock.uptimeMillis()-next.time<EXPIRY_MS)arrive(resumed,next);
                }
                attach(resumed);
                ALIVE.put(resumed,Boolean.TRUE);
                Hold live=hold;if(live!=null)live.resumed(resumed);
                Drops.listen(resumed);
            }
            @Override public void onActivityPaused(Activity paused){
                Pending next=pending;
                // Older Android only honours this right after the switch, which a pause still is.
                if(next!=null && next.armed && next.source.get()==paused)paused.overridePendingTransition(0,0);
                // A window covered mid-drag keeps its bubble, as it may show again before the finger lifts.
                Hold live=hold;
                if(live==null || live.released){Lens lens=LENSES.get(paused);if(lens!=null)lens.reset();}
            }
            @Override public void onActivityDestroyed(Activity destroyed){LENSES.remove(destroyed);ALIVE.remove(destroyed);}
            @Override public void onActivityCreated(Activity created,Bundle state){
                ALIVE.put(created,Boolean.TRUE);
                Hold live=hold;if(live!=null)live.created(created);
            }
            @Override public void onActivityStarted(Activity started){Drops.listen(started);}
            @Override public void onActivityPostCreated(Activity created,Bundle state){Drops.listen(created);}
            @Override public void onActivityStopped(Activity stopped){ }
            @Override public void onActivitySaveInstanceState(Activity saved,Bundle state){ }
        });
    }

    /** The first tab screen is resumed before any tab is chosen, so the drag lens starts there. */
    public static void onBarReady(Activity activity){
        if(!enabled(activity))return;
        install(activity);
        attach(activity);
    }

    static View nav(Activity activity){
        View decor=activity.getWindow()==null ? null:activity.getWindow().peekDecorView();
        if(decor==null)return null;
        View nav=SurfaceAppearanceTweaks.find(decor,"bottom_navigation_view");
        return nav!=null && nav.getVisibility()==View.VISIBLE && nav.getParent() instanceof ViewGroup ? nav:null;
    }

    private static int tab(Activity activity){
        try{
            if(current==null){
                Class<?> type=activity.getClass();
                while(type!=null && current==null){
                    try{current=type.getDeclaredField("K");}catch(NoSuchFieldException missing){type=type.getSuperclass();}
                }
                if(current==null)return -1;
                current.setAccessible(true);
            }
            return current.getInt(activity);
        }catch(ReflectiveOperationException | IllegalArgumentException error){return -1;}
    }

    private static Menu menu(View nav){
        try{
            if(menu==null)menu=Class.forName("com.google.android.material.navigation.NavigationBarView",false,nav.getContext().getClassLoader()).getMethod("getMenu");
            return menu.getDeclaringClass().isInstance(nav) ? (Menu)menu.invoke(nav):null;
        }catch(ReflectiveOperationException | RuntimeException error){return null;}
    }

    /** Position among the visible bar items, so a hidden Subscriptions button is skipped. */
    private static int position(View nav,int tab){
        if(tab<0 || tab>=ITEMS.length)return -1;
        Menu items=menu(nav);if(items==null)return -1;
        int id=Ids.view(nav,ITEMS[tab]),index=0;
        for(int i=0;i<items.size();i++){
            MenuItem item=items.getItem(i);
            if(!item.isVisible())continue;
            if(item.getItemId()==id)return index;
            index++;
        }
        return -1;
    }

    /**
     * The old page as it was last seen. A copy of the screen itself is used when it is ready, as
     * the glass toolbar cannot be recorded into a picture and would show up black there.
     */
    private static final class Shot {
        Picture picture;Bitmap bitmap;
        /** Where the pages stood, in tabs, when this was taken. */
        float position;
    }

    private static Shot capture(Activity activity,View nav,int tab){
        View decor=activity.getWindow().getDecorView();
        int width=decor.getWidth(),height=decor.getHeight();
        if(width==0 || height==0)return null;
        Shot shot=new Shot();
        shot.position=Pager.at(tab);
        Picture picture=new Picture();
        int visibility=nav.getVisibility();
        try{
            Canvas canvas=picture.beginRecording(width,height);
            nav.setVisibility(View.INVISIBLE);
            decor.draw(canvas);
            picture.endRecording();
            shot.picture=picture;
        }catch(RuntimeException error){
            shot.picture=null;
        }finally{
            nav.setVisibility(visibility);
        }
        if(Build.VERSION.SDK_INT>=26)Api26.copy(activity,nav,shot,width,height);
        return shot.picture==null && Build.VERSION.SDK_INT<26 ? null:shot;
    }

    @android.annotation.TargetApi(26)
    private static final class Api26 {
        static void copy(Activity activity,View nav,Shot shot,int width,int height){
            try{
                Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
                int[] where=new int[2];nav.getLocationInWindow(where);
                android.graphics.Rect bar=new android.graphics.Rect(where[0],where[1],where[0]+nav.getWidth(),where[1]+nav.getHeight());
                android.view.PixelCopy.request(activity.getWindow(),bitmap,result->{
                    if(result!=android.view.PixelCopy.SUCCESS)return;
                    // The bar stays where it is during the slide, so its old copy is left out.
                    Paint clear=new Paint();clear.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR));
                    new Canvas(bitmap).drawRect(bar,clear);
                    shot.bitmap=bitmap;
                },new android.os.Handler(android.os.Looper.getMainLooper()));
            }catch(RuntimeException|OutOfMemoryError error){
                // The recorded picture is used instead.
            }
        }
    }

    // ---- The new page arrives ----


    private static void arrive(Activity activity,Pending from){
        View nav=nav(activity);
        if(nav==null){
            // Sliding is not possible without a bar to anchor to, so the page simply appears.
            return;
        }
        if(!slides(activity)){
            // Without the slide the new tab simply appears; a bubble that came with it still settles.
            Lens lens=lens(activity,nav);
            if(lens!=null && from.lens && hold==null)lens.settle(from.to,true);
            return;
        }
        ViewGroup parent=(ViewGroup)nav.getParent();
        Slide slide=new Slide(parent,nav,from.snapshot,from.to);
        // The pages are placed before the first frame, so the new page never flashes in place.
        parent.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                if(parent.getWidth()==0)return true;
                if(parent.getViewTreeObserver().isAlive())parent.getViewTreeObserver().removeOnPreDrawListener(this);
                Pager.go(from.from,from.to,slide);
                Lens lens=lens(activity,nav);
                if(lens!=null && from.lens && hold==null)lens.settle(from.to,true);
                return true;
            }
        });
    }

    /** Slides a page that is already open into place over a picture of the one before it. */
    private static void slide(Activity activity,Shot snapshot,int from,int to){
        View nav=nav(activity);
        if(nav==null || !slides(activity))return;
        Pager.go(from,to,new Slide((ViewGroup)nav.getParent(),nav,snapshot,to));
    }

    /**
     * Every screen's pages sit on one shared strip, measured in tabs. A spring pulls the strip toward the tab
     * being shown, so a switch made mid-slide carries on from where the pages are, at the speed they have,
     * and the further behind they are the faster they catch up.
     */
    private static final class Pager implements android.view.Choreographer.FrameCallback {
        static final Pager INSTANCE=new Pager();
        static final ArrayList<Slide> SLIDES=new ArrayList<>();
        static final float STIFFNESS=19f;
        static float position,velocity;static int target;static boolean running;static long frame;

        static float at(int tab){return running ? position:tab;}

        static void go(int from,int to,Slide slide){
            if(!running){position=from;velocity=0;}
            target=to;
            // A screen slid again takes its pages back first, so their resting places are known.
            for(int i=SLIDES.size()-1;i>=0;i--){
                Slide old=SLIDES.get(i);
                if(old.parent==slide.parent || !old.parent.isAttachedToWindow()){old.finish();SLIDES.remove(i);}
            }
            slide.prepare();
            SLIDES.add(slide);
            slide.apply(position);
            if(!running){running=true;frame=0;android.view.Choreographer.getInstance().postFrameCallback(INSTANCE);}
        }

        @Override public void doFrame(long nanos){
            long now=nanos/1000000L;
            float dt=frame==0 ? 1/120f:Math.min(.034f,(now-frame)/1000f);frame=now;
            // A critically damped spring, stepped finely so it stays smooth at any refresh rate.
            for(int step=0;step<4;step++){
                float h=dt/4;
                float pull=STIFFNESS*STIFFNESS*(target-position)-2*STIFFNESS*velocity;
                velocity+=pull*h;position+=velocity*h;
            }
            boolean still=Math.abs(target-position)<.002f && Math.abs(velocity)<.02f;
            if(still){position=target;velocity=0;}
            for(Slide slide:SLIDES)slide.apply(position);
            if(still){
                running=false;
                for(Slide slide:SLIDES)slide.finish();
                SLIDES.clear();
                return;
            }
            android.view.Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private static final class Slide {
        final ViewGroup parent;final ArrayList<View> pages=new ArrayList<>();final Shot snapshot;final int tab;
        float[] origins;Drawable background;Backdrop backdrop;boolean prepared,done;
        Slide(ViewGroup parent,View nav,Shot snapshot,int tab){
            this.parent=parent;this.snapshot=snapshot;this.tab=tab;
            for(int i=0;i<parent.getChildCount();i++){View child=parent.getChildAt(i);if(child!=nav)pages.add(child);}
        }
        void prepare(){
            if(prepared)return;
            prepared=true;
            origins=new float[pages.size()];
            for(int i=0;i<pages.size();i++)origins[i]=pages.get(i).getTranslationX();
            if(snapshot!=null){
                background=parent.getBackground();
                backdrop=new Backdrop(background,snapshot,parent);
                parent.setBackground(backdrop);
            }
        }
        /** This screen's page sits at its own tab on the strip, the picture of the one before at where it was. */
        void apply(float position){
            if(done || !prepared)return;
            float width=parent.getWidth();
            for(int i=0;i<pages.size();i++)pages.get(i).setTranslationX(origins[i]+(tab-position)*width);
            if(backdrop!=null){backdrop.shift=-(position-snapshot.position)*width;backdrop.invalidateSelf();}
        }
        void finish(){
            if(done)return;
            done=true;
            if(prepared)for(int i=0;i<pages.size();i++)pages.get(i).setTranslationX(origins[i]);
            if(backdrop!=null && parent.getBackground()==backdrop)parent.setBackground(background);
            backdrop=null;
        }
    }

    /** The parent's own background, with the old page's picture drawn over it at the window origin. */
    private static final class Backdrop extends Drawable {
        final Drawable original;final Shot picture;final View host;float shift;final int[] location=new int[2];
        Backdrop(Drawable original,Shot picture,View host){this.original=original;this.picture=picture;this.host=host;}
        @Override public void draw(Canvas canvas){
            if(original!=null){original.setBounds(getBounds());original.draw(canvas);}
            Bitmap bitmap=picture.bitmap;
            if(bitmap==null && (picture.picture==null || (Build.VERSION.SDK_INT>=28 && picture.picture.requiresHardwareAcceleration() && !canvas.isHardwareAccelerated())))return;
            host.getLocationInWindow(location);
            int save=canvas.save();
            canvas.clipRect(getBounds());
            canvas.translate(shift-location[0],-location[1]);
            if(bitmap!=null)canvas.drawBitmap(bitmap,0,0,null);
            else canvas.drawPicture(picture.picture);
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int alpha){ }
        @Override public void setColorFilter(ColorFilter filter){ }
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }

    // ---- Dragging along the bar ----

    /**
     * Touches on the bar are watched in the window's own dispatch, before any view. Patcheddit
     * rebuilds and clears listeners on the bar items, so the items themselves are left alone.
     */
    private static void attach(Activity activity){
        if(!enabled(activity) || activity.getWindow()==null)return;
        android.view.Window window=activity.getWindow();
        android.view.Window.Callback current=window.getCallback();
        if(current==null || java.lang.reflect.Proxy.isProxyClass(current.getClass()))return;
        Gesture gesture=new Gesture(activity);
        android.view.Window.Callback original=current;
        window.setCallback((android.view.Window.Callback)java.lang.reflect.Proxy.newProxyInstance(
            android.view.Window.Callback.class.getClassLoader(),new Class<?>[]{android.view.Window.Callback.class},
            (proxy,method,args)->{
                if("dispatchTouchEvent".equals(method.getName()) && args!=null && args.length==1 && args[0] instanceof MotionEvent){
                    if(gesture.intercept(original,(MotionEvent)args[0]))return true;
                }
                try{return method.invoke(original,args);}
                catch(java.lang.reflect.InvocationTargetException error){throw error.getCause();}
            }));
    }

    private static Lens lens(Activity activity,View nav){
        Lens lens=LENSES.get(activity);
        if(lens!=null && lens.nav.get()==nav)return lens;
        if(lens!=null)lens.detach();
        if(!(nav.getParent() instanceof ViewGroup))return null;
        lens=new Lens(nav);
        ((ViewGroup)nav.getParent()).getOverlay().add(lens);
        LENSES.put(activity,lens);
        return lens;
    }

    /** The visible position of the selected tab, so a hidden Subscriptions button is skipped. */
    private static int checked(View nav){
        Menu items=menu(nav);if(items==null)return -1;
        int visible=0;
        for(int i=0;i<items.size();i++){
            MenuItem item=items.getItem(i);
            if(!item.isVisible())continue;
            if(item.isChecked())return visible;
            visible++;
        }
        return -1;
    }

    private static int itemId(View nav,int index){
        Menu items=menu(nav);if(items==null || index<0)return 0;
        int visible=0;
        for(int i=0;i<items.size();i++){
            MenuItem item=items.getItem(i);
            if(!item.isVisible())continue;
            if(visible++==index)return item.getItemId();
        }
        return 0;
    }

    /** Selecting through the bar runs the same listener a tap would. */
    static void openTab(Activity activity,View nav,int index){
        Pending next=pending;
        // One switch at a time from each screen.
        if(next!=null && next.armed && next.source.get()==activity && SystemClock.uptimeMillis()-next.time<1500)return;
        choose(activity,nav,index);
    }

    private static boolean choose(Activity activity,View nav,int index){
        int from=checked(nav),id=itemId(nav,index);
        if(id==0 || index==from)return false;
        touched(activity,nav,from,index);
        nav.post(()->{
            try{nav.getClass().getMethod("setSelectedItemId",int.class).invoke(nav,id);}catch(ReflectiveOperationException | RuntimeException ignored){}
        });
        return true;
    }

    private static final WeakHashMap<Activity,Boolean> ALIVE=new WeakHashMap<>();
    private static Hold hold;

    /**
     * A drag along the bar that is still going. It runs as a system drag received by the screen it
     * started on, so each tab passed over opens for real on top of it. Those screens are marked
     * see-through and let touches pass, which keeps the one underneath showing and receiving the
     * drag; the chosen one becomes a normal screen again when the finger lifts. Home sits below every
     * other tab, so it is shown by making the starting screen invisible rather than by opening it.
     */
    private static final class Hold {
        final WeakReference<Activity> holder;final int holderTab;
        final ArrayList<WeakReference<Activity>> opened=new ArrayList<>();
        WeakReference<Activity> shown;int shownTab,want=-1;float rawX;
        boolean busy,revealed,released,finishHolder,done,dragging;long busyAt;
        Hold(Activity activity,int tab){
            holder=new WeakReference<>(activity);holderTab=tab;shown=holder;shownTab=tab;
            Activity main=main(activity);
            if(main!=null)main.getWindow().setWindowAnimations(android.R.style.Animation);
        }

        void moved(float raw){
            long now=SystemClock.uptimeMillis();
            if(eventAt!=0 && now>eventAt && now-eventAt<100){
                float speed=(raw-rawX)/(now-eventAt);
                fingerSpeed=fingerSpeed*.5f+speed*.5f;
            }else if(eventAt!=0)fingerSpeed=0;
            eventAt=now;
            rawX=raw;
            if(!predicting){predicting=true;android.view.Choreographer.getInstance().postFrameCallback(predictor);}
            Lens lens=place(raw,false);if(lens==null)return;
            if(!released && lens.last>=0 && lens.last!=shownTab)show(lens.last);
            else if(!released && lens.last==shownTab)want=-1;
        }

        /** Puts the bubble at a position in every window of the drag; returns the shown window's bubble. */
        float placedX;
        Lens place(float raw,boolean guess){
            placedX=raw;
            Activity current=shown.get();if(current==null)return null;
            View nav=nav(current);if(nav==null)return null;
            Lens lens=lens(current,nav);if(lens==null)return null;
            if(guess)lens.shadow(local(nav,raw));else lens.follow(local(nav,raw));
            // Every other window of the drag keeps its bubble under the finger too, so whichever is on top shows it.
            if(!released){
                Activity start=holder.get();
                if(start!=null && start!=current)shadow(start);
                for(WeakReference<Activity> each:opened){Activity other=each.get();if(other!=null && other!=current)shadow(other);}
            }
            return lens;
        }

        /**
         * While a screen opens or closes, Android holds back the finger's positions for a moment. Rather than
         * wait and then jump, the bubble carries on at the finger's last speed, easing off, until they return.
         */
        long eventAt;float fingerSpeed;boolean predicting;
        final android.view.Choreographer.FrameCallback predictor=new android.view.Choreographer.FrameCallback(){
            @Override public void doFrame(long nanos){
                if(done || released){predicting=false;return;}
                long idle=SystemClock.uptimeMillis()-eventAt;
                if(idle>GAP_MS && Math.abs(fingerSpeed)>.05f){
                    float travel=fingerSpeed*GLIDE_MS*(1-(float)Math.exp(-Math.min(idle,4*GLIDE_MS)/(float)GLIDE_MS));
                    place(rawX+travel,true);
                }
                android.view.Choreographer.getInstance().postFrameCallback(this);
            }
        };

        void show(int tab){
            if(done || tab<0)return;
            if(busy && SystemClock.uptimeMillis()-busyAt>2000)busy=false;
            if(busy){want=tab;return;}
            if(tab==shownTab){want=-1;return;}
            want=-1;
            Activity start=holder.get();if(start==null)return;
            View startNav=nav(start);if(startNav==null)return;
            Activity before=shown.get();
            View beforeNav=before==null ? null:nav(before);
            Shot picture=beforeNav==null || !slides(before) ? null:capture(before,beforeNav,shownTab);
            int from=shownTab;
            int home=position(startNav,0);
            if(tab==holderTab){
                // Back to the starting screen: everything opened since is hidden, and closed once the finger lifts.
                closeOpened(null);reveal(false);
                checkItem(startNav,tab);
                becomeShown(start,tab);slide(start,picture,from,tab);
                return;
            }
            if(tab==home){
                Activity main=main(start);if(main==null)return;
                closeOpened(null);reveal(true);
                becomeShown(main,tab);slide(main,picture,from,tab);
                return;
            }
            // The switch starts from the screen being looked at, whose bar shows the tab it is on.
            Activity top=before!=null && !before.isFinishing() ? before:top();if(top==null)return;
            View topNav=nav(top);if(topNav==null)return;
            busy=true;busyAt=SystemClock.uptimeMillis();
            if(!choose(top,topNav,tab)){busy=false;return;}
            Pending next=pending;
            if(next!=null){next.from=shownTab;next.snapshot=picture;next.lens=true;}
        }

        /** The newest screen opened during the drag, or the starting one. */
        Activity top(){
            for(int i=opened.size()-1;i>=0;i--){Activity activity=opened.get(i).get();if(activity!=null && !activity.isFinishing())return activity;}
            return holder.get();
        }

        void shadow(Activity activity){
            if(activity.isFinishing())return;
            View nav=nav(activity);
            if(nav==null || nav.getWidth()==0)return;
            Lens lens=lens(activity,nav);
            if(lens==null)return;
            // Every window draws the very same bubble, so the one on top never jumps when another takes over.
            Activity lead=shown.get();
            Lens leader=lead==null || lead==activity ? null:LENSES.get(lead);
            if(leader!=null && leader.size>.05f)lens.mirror(leader);
            else lens.shadow(local(nav,rawX));
        }

        void created(Activity activity){
            if(done || !busy || activity==holder.get())return;
            opened.add(new WeakReference<>(activity));
            // From its very first frame, before it has even started, a new tab shows the bubble at the finger.
            View decor=activity.getWindow().getDecorView();
            float[] applied={Float.NaN};
            decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
                @Override public boolean onPreDraw(){
                    if(done || released || activity.isFinishing()){
                        if(decor.getViewTreeObserver().isAlive())decor.getViewTreeObserver().removeOnPreDrawListener(this);
                        return true;
                    }
                    if(applied[0]!=rawX && shown.get()!=activity){
                        View nav=nav(activity);
                        if(nav!=null && nav.getWidth()>0){applied[0]=rawX;shadow(activity);}
                    }
                    return true;
                }
            });
            Api30.translucent(activity,true);
            // The drag stays with the screen it started on only while the new one lets it pass through.
            if(activity.getWindow()!=null)activity.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        }

        void resumed(Activity activity){
            if(done || !contains(activity))return;
            busy=false;
            closeOpened(activity);
            View nav=nav(activity);
            int tab=nav==null ? -1:checked(nav);
            becomeShown(activity,tab);
            if(want>=0 && want!=shownTab){int next=want;want=-1;activity.getWindow().getDecorView().post(()->show(next));}
            else if(released)activity.getWindow().getDecorView().post(this::finish);
        }

        boolean contains(Activity activity){
            for(WeakReference<Activity> each:opened)if(each.get()==activity)return true;
            return false;
        }

        void becomeShown(Activity activity,int tab){
            Activity before=shown.get();
            // Covered windows keep their bubble at the finger, ready for when they show again; it goes once the finger lifts.
            if(released && before!=null && before!=activity){Lens old=LENSES.get(before);if(old!=null)old.reset();}
            shown=new WeakReference<>(activity);shownTab=tab;
            View nav=nav(activity);
            Lens lens=nav==null ? null:lens(activity,nav);
            if(lens!=null){
                if(released){lens.settle(tab,true);return;}
                // The new window takes over the bubble exactly as it was drawn, then keeps following.
                Lens leader=before==null || before==activity ? null:LENSES.get(before);
                if(leader!=null && leader!=lens && leader.size>.05f)lens.mirror(leader);
                lens.follow(local(nav,placedX));
            }
        }

        void closeOpened(Activity keep){
            for(int i=opened.size()-1;i>=0;i--){
                Activity activity=opened.get(i).get();
                if(activity==keep)continue;
                opened.remove(i);
                if(activity!=null && !activity.isFinishing())quietly(activity);
            }
        }

        /** Hides the starting screen so Home beneath it shows, while it keeps the finger. */
        void reveal(boolean on){
            Activity start=holder.get();if(start==null || revealed==on)return;
            revealed=on;
            View decor=start.getWindow().getDecorView();
            if(on){
                Api30.translucent(start,true);
                // Home needs a moment to draw again before the screen over it disappears.
                decor.postDelayed(()->{if(revealed && !done)decor.setAlpha(0);},90);
            }else{
                decor.getViewTreeObserver().registerFrameCommitCallback(()->decor.post(()->{if(!revealed)Api30.translucent(start,false);}));
                decor.setAlpha(1);
                decor.invalidate();
            }
        }

        void lift(){
            if(released)return;
            released=true;
            Activity current=shown.get();
            View nav=current==null ? null:nav(current);
            Lens lens=nav==null ? null:lens(current,nav);
            int tab=lens==null ? shownTab:lens.nearest(lens.clamp(local(nav,rawX)));
            if(tab>=0 && tab!=shownTab){show(tab);}
            if(!busy)finish();
            else{
                View decor=holder.get()==null ? null:holder.get().getWindow().getDecorView();
                // A tab that never opens (a sign-in prompt, say) must not leave the drag hanging.
                if(decor!=null)decor.postDelayed(()->{if(!done){busy=false;finish();}},2000);
            }
        }

        void finish(){
            if(done)return;
            done=true;
            if(hold==this)hold=null;
            Activity start=holder.get(),current=shown.get();
            View nav=current==null ? null:nav(current);
            Lens lens=nav==null ? null:lens(current,nav);
            if(lens!=null)lens.release(local(nav,rawX),true);
            // The covered windows' bubbles were only there in case they showed again.
            if(start!=null && start!=current){Lens other=LENSES.get(start);if(other!=null)other.reset();}
            if(current==start){closeOpened(null);reveal(false);return;}
            if(revealed){
                // Home was chosen: like opening Home normally, the screens above it close.
                closeOpened(null);
                if(start!=null){start.getWindow().getDecorView().setAlpha(0);quietly(start);}
                return;
            }
            closeOpened(current);
            if(current!=null){
                Api30.translucent(current,false);
                if(current.getWindow()!=null)current.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            }
            reveal(false);
            if(start!=null && finishHolder)quietly(start);
        }
    }

    private static float local(View nav,float raw){
        int[] location=new int[2];
        ((View)nav.getParent()).getLocationOnScreen(location);
        return raw-location[0];
    }

    /** Ticks a bar item without running its listener, for a screen shown again during a drag. */
    private static void checkItem(View nav,int index){
        Menu items=menu(nav);int id=itemId(nav,index);
        if(items==null || id==0)return;
        MenuItem item=items.findItem(id);
        if(item!=null && !item.isChecked())item.setChecked(true);
    }

    private static Activity main(Activity except){
        for(Activity activity:ALIVE.keySet()){
            if(activity!=null && activity!=except && !activity.isFinishing() &&
                activity.getClass().getName().equals("com.rubenmayayo.reddit.ui.submissions.subreddit.MainActivity"))return activity;
        }
        return null;
    }

    private static void quietly(Activity activity){
        if(Build.VERSION.SDK_INT>=34)activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,0,0);
        activity.finish();
        activity.overridePendingTransition(0,0);
    }

    private static final class Api30 {
        static void translucent(Activity activity,boolean on){
            if(Build.VERSION.SDK_INT<30)return;
            try{activity.setTranslucent(on);}catch(RuntimeException ignored){}
        }
    }

    /** Receives the system drag on every tab screen, including ones opened during it. */
    private static final class Drops implements View.OnDragListener {
        static final Object TOKEN=new Object();
        static final String MIME="application/x-shikify-tab";
        static final int TAG=0x7f5f0013;
        static final class Shadow extends View.DragShadowBuilder {
            @Override public void onProvideShadowMetrics(android.graphics.Point size,android.graphics.Point touch){size.set(1,1);touch.set(0,0);}
            @Override public void onDrawShadow(Canvas canvas){ }
        }
        final WeakReference<Activity> owner;final int[] location=new int[2];
        Drops(Activity activity){owner=new WeakReference<>(activity);}
        static void listen(Activity activity){
            if(Build.VERSION.SDK_INT<30 || activity.getWindow()==null)return;
            View decor=activity.getWindow().peekDecorView();
            if(decor==null || decor.getTag(TAG)!=null)return;
            decor.setTag(TAG,Boolean.TRUE);
            decor.setOnDragListener(new Drops(activity));
        }
        @Override public boolean onDrag(View host,android.view.DragEvent event){
            android.content.ClipDescription description=event.getClipDescription();
            if(event.getLocalState()!=TOKEN && (description==null || !description.hasMimeType(MIME)))return false;
            Hold live=hold;
            Activity activity=owner.get();
            if(event.getAction()==android.view.DragEvent.ACTION_DRAG_STARTED)return true;
            if(live==null)return true;
            host.getLocationOnScreen(location);
            float raw=event.getX()+location[0];
            switch(event.getAction()){
                case android.view.DragEvent.ACTION_DRAG_LOCATION:live.moved(raw);break;
                case android.view.DragEvent.ACTION_DROP:live.rawX=raw;live.lift();break;
                case android.view.DragEvent.ACTION_DRAG_ENDED:live.lift();break;
                default:break;
            }
            return true;
        }
    }

    private static final class Gesture {
        final WeakReference<Activity> owner;
        boolean tracking,dragging;float downX;int slop;Hold live;
        final int[] location=new int[2];
        Gesture(Activity activity){owner=new WeakReference<>(activity);}
        /** Returns true when the event was used here and must not reach the page. */
        boolean intercept(android.view.Window.Callback page,MotionEvent event){
            Activity activity=owner.get();
            if(activity==null || !enabled(activity))return false;
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){
                tracking=false;dragging=false;live=null;
                View nav=nav(activity);
                if(nav==null || event.getPointerCount()!=1)return false;
                nav.getLocationOnScreen(location);
                float slack=8*nav.getResources().getDisplayMetrics().density;
                if(event.getRawX()<location[0] || event.getRawX()>location[0]+nav.getWidth() ||
                    event.getRawY()<location[1]-slack || event.getRawY()>location[1]+nav.getHeight()+slack)return false;
                Lens lens=lens(activity,nav);if(lens==null)return false;
                if(slop==0)slop=ViewConfiguration.get(activity).getScaledTouchSlop();
                tracking=true;downX=event.getRawX();
                // The bubble waits for a drag, so a plain tap shows only the bar's own press.
                return false;
            }
            if(!tracking)return false;
            // Once tabs open over this screen its bar is covered, so the drag is handed to the hold.
            if(live!=null){
                switch(action){
                    case MotionEvent.ACTION_MOVE:live.moved(event.getRawX());return true;
                    case MotionEvent.ACTION_CANCEL:
                        // The system drag takes the finger from here on; its events end the hold.
                        if(live.dragging || (event.getFlags()&0x20)!=0){tracking=false;live=null;return true;}
                    case MotionEvent.ACTION_UP:
                        tracking=false;live.rawX=event.getRawX();live.lift();live=null;return true;
                    default:return true;
                }
            }
            View nav=nav(activity);
            Lens lens=nav==null ? null:lens(activity,nav);
            if(lens==null){tracking=false;return false;}
            float x=x(nav,event);
            switch(action){
                case MotionEvent.ACTION_MOVE:
                    // With dragging turned off the bar behaves as Boost's own, a swipe included.
                    if(!dragging && !drags(activity)){tracking=false;return false;}
                    if(!dragging && Math.abs(event.getRawX()-downX)>slop){
                        dragging=true;
                        lens.press(x);
                        // The page stops seeing this gesture: no item stays pressed and no list scrolls.
                        MotionEvent cancel=MotionEvent.obtain(event);cancel.setAction(MotionEvent.ACTION_CANCEL);
                        page.dispatchTouchEvent(cancel);cancel.recycle();
                        if(switchesWhileDragging(activity)){
                            Hold old=hold;if(old!=null)old.finish();
                            Hold next=new Hold(activity,checked(nav));
                            hold=next;next.moved(event.getRawX());
                            // A system drag belongs to the window manager rather than this screen, so it
                            // keeps going when a tab opens on top; Android drops a plain touch at that point.
                            android.content.ClipData data=new android.content.ClipData("Shikify tab",new String[]{Drops.MIME},new android.content.ClipData.Item(""));
                            next.dragging=nav.startDragAndDrop(data,new Drops.Shadow(),Drops.TOKEN,0);
                            live=next;
                            return true;
                        }
                    }
                    if(!dragging)return false;
                    lens.drag(x);
                    return true;
                case MotionEvent.ACTION_UP:
                    tracking=false;
                    if(dragging){
                        // Without the system drag no tab opens mid-drag, so it opens on release.
                        dragging=false;
                        openTab(activity,nav,lens.release(x,true));
                        return true;
                    }
                    // A tap: the page's own click follows and opens the tab through whichever router is in charge.
                    int index=lens.nearest(lens.clamp(x));
                    if(slides(activity))touched(activity,nav,checked(nav),index);
                    return false;
                case MotionEvent.ACTION_CANCEL:
                    tracking=false;
                    if(dragging)lens.release(x,false);
                    boolean used=dragging;dragging=false;
                    return used;
                default:
                    return dragging;
            }
        }
        private float x(View nav,MotionEvent event){
            ((View)nav.getParent()).getLocationOnScreen(location);
            return event.getRawX()-location[0];
        }
    }

    /**
     * A glass lens over the bar. It follows the finger on a spring, stretches with speed and
     * magnifies the icons beneath it.
     */
    private static final class Lens extends Drawable implements ValueAnimator.AnimatorUpdateListener {
        final WeakReference<View> nav;
        final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),rim=new Paint(Paint.ANTI_ALIAS_FLAG),shade=new Paint(Paint.ANTI_ALIAS_FLAG),sheen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF shape=new RectF();final Path clip=new Path();final float density;
        float x,velocity,target,size,sizeTarget;boolean dragged;int last=-1;long frame;
        ValueAnimator ticker;
        Lens(View nav){
            this.nav=new WeakReference<>(nav);
            Context context=nav.getContext();
            density=context.getResources().getDisplayMetrics().density;
            int surface=MaterialYouTweaks.color(context,"colorSurfaceContainerHighest",android.R.attr.colorBackground);
            fill.setColor(surface);
            rim.setStyle(Paint.Style.STROKE);rim.setStrokeWidth(1.2f*density);
            shade.setColor(Color.TRANSPARENT);
            if(Build.VERSION.SDK_INT>=28)shade.setShadowLayer(14*density,0,5*density,0x55000000);
        }
        void detach(){
            reset();
            View view=nav.get();
            if(view!=null && view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).getOverlay().remove(this);
        }
        void reset(){
            if(ticker!=null){ticker.cancel();ticker=null;}
            size=sizeTarget=0;velocity=0;dragged=false;invalidateSelf();
        }
        ArrayList<float[]> centers(){
            // A tab opened mid-drag lays its bar out wider at first, before the hidden buttons are taken out.
            // The starting screen's bar is settled, and every tab's bar ends up the same, so its positions are used.
            Hold live=hold;
            if(live!=null && !live.done){
                Activity start=live.holder.get();
                Lens settled=start==null || start.isFinishing() ? null:LENSES.get(start);
                if(settled!=null && settled!=this){
                    ArrayList<float[]> centers=settled.own();
                    if(!centers.isEmpty())return centers;
                }
            }
            return own();
        }
        ArrayList<float[]> own(){
            ArrayList<float[]> centers=new ArrayList<>();
            View bar=nav.get();
            if(!(bar instanceof ViewGroup) || ((ViewGroup)bar).getChildCount()==0 || !(((ViewGroup)bar).getChildAt(0) instanceof ViewGroup))return centers;
            ViewGroup items=(ViewGroup)((ViewGroup)bar).getChildAt(0);
            for(int i=0;i<items.getChildCount();i++){
                View item=items.getChildAt(i);
                // A bar that has not been laid out yet reports every item at 0, which would pull the bubble aside.
                if(item.getVisibility()!=View.VISIBLE || item.getWidth()==0)continue;
                centers.add(new float[]{bar.getX()+items.getX()+item.getX()+item.getWidth()/2f,item.getWidth()});
            }
            return centers;
        }
        int nearest(float at){
            ArrayList<float[]> centers=centers();int best=-1;float distance=Float.MAX_VALUE;
            for(int i=0;i<centers.size();i++){float d=Math.abs(centers.get(i)[0]-at);if(d<distance){distance=d;best=i;}}
            return best;
        }
        float clamp(float at){
            ArrayList<float[]> centers=centers();if(centers.isEmpty())return at;
            return Math.max(centers.get(0)[0],Math.min(centers.get(centers.size()-1)[0],at));
        }
        void press(float at){
            at=clamp(at);
            if(size<.05f){x=at;velocity=0;}
            target=at;sizeTarget=1;dragged=false;last=nearest(at);ticked=last;run();
        }
        /** Continues a drag that may have started on another tab's screen. */
        boolean quiet;
        /** Follows the finger without the haptic tick, for windows other than the one being shown. */
        void shadow(float at){quiet=true;follow(at);quiet=false;}
        int ticked=-1;
        void mirror(Lens lead){
            x=lead.x;velocity=lead.velocity;target=lead.target;size=lead.size;sizeTarget=lead.sizeTarget;
            dragged=true;last=lead.last;frame=lead.frame;
            run();invalidateSelf();
        }
        void follow(float at){
            if(size<.05f){x=clamp(at);velocity=0;size=1;}
            sizeTarget=1;dragged=true;drag(at);
        }
        void drag(float at){
            dragged=true;target=clamp(at);
            int index=nearest(target);
            if(index!=last)last=index;
            if(index!=ticked && !quiet){
                ticked=index;
                View bar=nav.get();
                if(bar!=null && SurfaceSettingsActivity.enabled(bar.getContext(),"touch_haptics"))
                    bar.performHapticFeedback(Build.VERSION.SDK_INT>=34 ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK:HapticFeedbackConstants.CLOCK_TICK);
            }
            run();
        }
        int release(float at,boolean snap){
            int index=nearest(snap ? clamp(at):target);
            ArrayList<float[]> centers=centers();
            if(index>=0 && snap)target=centers.get(index)[0];
            sizeTarget=0;run();
            return index;
        }
        /** On the new page the lens shrinks into the chosen tab. */
        void settle(int index,boolean fromDrag){
            ArrayList<float[]> centers=centers();
            if(index<0 || index>=centers.size())return;
            x=target=centers.get(index)[0];velocity=0;
            size=fromDrag ? .9f:.55f;sizeTarget=0;run();
        }
        void run(){
            // An overlay only redraws the area its drawable covers, so the lens covers the whole host.
            View bar=nav.get();
            if(bar!=null && bar.getParent() instanceof View){View host=(View)bar.getParent();setBounds(0,0,host.getWidth(),host.getHeight());}
            if(ticker!=null)return;
            frame=0;
            ticker=ValueAnimator.ofFloat(0,1);ticker.setDuration(1000);ticker.setRepeatCount(ValueAnimator.INFINITE);
            ticker.addUpdateListener(this);ticker.start();
        }
        @Override public void onAnimationUpdate(ValueAnimator animation){
            long now=android.view.animation.AnimationUtils.currentAnimationTimeMillis();
            float dt=frame==0 ? 1/60f:Math.min(.05f,(now-frame)/1000f);frame=now;
            // Slightly underdamped, so a fast flick wobbles once before it settles.
            float stiffness=520,damping=2*(float)Math.sqrt(stiffness)*.72f;
            velocity+=((target-x)*stiffness-velocity*damping)*dt;x+=velocity*dt;
            size+=(sizeTarget-size)*Math.min(1,dt*(sizeTarget>size ? 18:13));
            boolean still=Math.abs(target-x)<.5f && Math.abs(velocity)<5;
            if(still){x=target;velocity=0;}
            if(sizeTarget==0 && size<.02f && still){size=0;if(ticker!=null){ticker.cancel();ticker=null;}}
            invalidateSelf();
        }
        @Override public void draw(Canvas canvas){
            View bar=nav.get();
            if(bar==null || size<=0.01f || !(bar instanceof ViewGroup) || ((ViewGroup)bar).getChildCount()==0)return;
            ArrayList<float[]> centers=centers();if(centers.isEmpty())return;
            float item=centers.get(0)[1],height=bar.getHeight(),cy=bar.getY()+height/2f;
            float stretch=Math.min(.32f,Math.abs(velocity)/(2600*density));
            float restWidth=item*.82f,restHeight=height-14*density,bigWidth=item*1.18f+18*density,bigHeight=height+16*density;
            float width=(restWidth+(bigWidth-restWidth)*size)*(1+stretch),tall=(restHeight+(bigHeight-restHeight)*size)*(1-stretch*.45f);
            shape.set(x-width/2,cy-tall/2,x+width/2,cy+tall/2);
            float radius=tall/2,alpha=Math.min(1,size*1.6f);
            int save=canvas.save();
            if(Build.VERSION.SDK_INT>=28){shade.setAlpha(Math.round(255*alpha));canvas.drawRoundRect(shape,radius,radius,shade);}
            clip.reset();clip.addRoundRect(shape,radius,radius,Path.Direction.CW);
            canvas.clipPath(clip);
            fill.setAlpha(Math.round(250*alpha));
            canvas.drawRoundRect(shape,radius,radius,fill);
            // The icons under the lens, drawn again a little larger and centred on it.
            View items=((ViewGroup)bar).getChildAt(0);
            float zoom=1+.2f*size;
            int zoomed=canvas.save();
            canvas.scale(zoom,zoom,x,cy);
            canvas.translate(bar.getX()+items.getX(),bar.getY()+items.getY());
            if(alpha<1)canvas.saveLayerAlpha(new RectF(0,0,items.getWidth(),items.getHeight()),Math.round(255*alpha));
            items.draw(canvas);
            canvas.restoreToCount(zoomed);
            sheen.setShader(new LinearGradient(0,shape.top,0,shape.bottom,new int[]{Color.argb(Math.round(46*alpha),255,255,255),Color.TRANSPARENT,Color.argb(Math.round(18*alpha),255,255,255)},new float[]{0,.55f,1},Shader.TileMode.CLAMP));
            canvas.drawRoundRect(shape,radius,radius,sheen);
            canvas.restoreToCount(save);
            rim.setShader(new LinearGradient(shape.left,shape.top,shape.right,shape.bottom,new int[]{Color.argb(Math.round(150*alpha),255,255,255),Color.argb(Math.round(26*alpha),255,255,255),Color.argb(Math.round(90*alpha),255,255,255)},null,Shader.TileMode.CLAMP));
            float inset=rim.getStrokeWidth()/2;
            canvas.drawRoundRect(shape.left+inset,shape.top+inset,shape.right-inset,shape.bottom-inset,radius-inset,radius-inset,rim);
        }
        @Override public void setAlpha(int alpha){ }
        @Override public void setColorFilter(ColorFilter filter){ }
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}

