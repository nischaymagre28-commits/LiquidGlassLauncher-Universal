package com.liquidglass.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Scroller;

/**
 * Custom zero-dependency smooth horizontal home screen pager with 5 liquid physics
 * transitions:
 *   0 = Water Drop Elastic (stretches/squishes like a liquid droplet!)
 *   1 = Liquid Wave (vertical sinusoidal ripple wave across pages!)
 *   2 = 3D Glass Depth (spatial parallax rotation & zoom!)
 *   3 = Ripple Zoom (droplet bounce zoom!)
 *   4 = Bubble Cascade (floating spring tilt!)
 */
public class WaterDropPagerView extends ViewGroup {
    private int currentPage = 0;
    private int transitionStyle = Prefs.TRANS_WATER_DROP;
    private final Scroller scroller;
    private final int touchSlop;
    private VelocityTracker velocityTracker;
    private float downX, downY, lastX;
    private boolean dragging = false;
    private boolean blockScroll = false;

    public interface PageListener {
        void onPageScroll(float pageOffset);
        void onPageSelected(int page);
        void onSwipeDownGesture();
    }

    private PageListener listener;

    public WaterDropPagerView(Context ctx) {
        super(ctx);
        scroller = new Scroller(ctx);
        touchSlop = ViewConfiguration.get(ctx).getScaledTouchSlop();
        setClipChildren(false);
        setClipToPadding(false);
    }

    public void setListener(PageListener listener) {
        this.listener = listener;
    }

    public void setTransitionStyle(int style) {
        this.transitionStyle = style;
        applyPageTransforms();
    }

    public int getCurrentPage() {
        return currentPage;
    }

    public int getPageCount() {
        return getChildCount();
    }

    public void setCurrentPage(int page, boolean smooth) {
        int count = getChildCount();
        if (count == 0) return;
        page = Math.max(0, Math.min(count - 1, page));
        currentPage = page;
        int targetX = page * getWidth();
        if (smooth && getWidth() > 0) {
            int dx = targetX - getScrollX();
            scroller.startScroll(getScrollX(), 0, dx, 0, Math.min(480, Math.max(240, Math.abs(dx) / 2 + 180)));
            invalidate();
        } else {
            scrollTo(targetX, 0);
            applyPageTransforms();
        }
        if (listener != null) listener.onPageSelected(currentPage);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(w, h);
        int cwSpec = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
        int chSpec = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(cwSpec, chSpec);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.layout(i * w, 0, (i + 1) * w, h);
        }
        scrollTo(currentPage * w, 0);
        applyPageTransforms();
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        if (getChildCount() <= 1 && listener == null) return false;
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                lastX = downX;
                dragging = false;
                blockScroll = false;
                if (!scroller.isFinished()) {
                    scroller.abortAnimation();
                    dragging = true;
                    return true;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(ev.getX() - downX);
                float dy = Math.abs(ev.getY() - downY);
                if (dx > touchSlop && dx > dy * 1.15f) {
                    dragging = true;
                    lastX = ev.getX();
                    return true;
                } else if (dy > touchSlop * 2.8f && (ev.getY() - downY) > 0 && !blockScroll && dy > dx * 1.8f) {
                    // Swipe down pulls notification shade cleanly!
                    blockScroll = true;
                    if (listener != null) listener.onSwipeDownGesture();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(ev);

        int w = getWidth();
        int maxScroll = Math.max(0, (getChildCount() - 1) * w);

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                lastX = downX;
                if (!scroller.isFinished()) scroller.abortAnimation();
                return true;
            case MotionEvent.ACTION_MOVE: {
                float x = ev.getX();
                float deltaX = lastX - x;
                lastX = x;
                int target = getScrollX() + Math.round(deltaX);
                // Elastic liquid rubber-band overscroll at edges!
                if (target < 0) target = Math.round(target * 0.35f + getScrollX() * 0.65f);
                else if (target > maxScroll) {
                    int over = target - maxScroll;
                    target = maxScroll + Math.round(over * 0.35f);
                }
                scrollTo(target, 0);
                applyPageTransforms();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                velocityTracker.computeCurrentVelocity(1000);
                float vx = velocityTracker.getXVelocity();
                velocityTracker.recycle();
                velocityTracker = null;
                dragging = false;

                int targetPage = currentPage;
                if (w > 0) {
                    if (vx < -450) targetPage = Math.min(getChildCount() - 1, currentPage + 1);
                    else if (vx > 450) targetPage = Math.max(0, currentPage - 1);
                    else targetPage = Math.max(0, Math.min(getChildCount() - 1, Math.round((float) getScrollX() / w)));
                }
                setCurrentPage(targetPage, true);
                return true;
            }
        }
        return super.onTouchEvent(ev);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), scroller.getCurrY());
            applyPageTransforms();
            postInvalidateOnAnimation();
        }
    }

    private void applyPageTransforms() {
        int w = getWidth();
        if (w <= 0) return;
        float pageOffset = (float) getScrollX() / w;
        if (listener != null) listener.onPageScroll(pageOffset);

        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            float pos = i - pageOffset; // 0 = centered, -1 = left, +1 = right
            float absPos = Math.abs(pos);
            float clamped = Math.min(1.5f, absPos);

            // Reset baseline
            child.setPivotX(w * 0.5f);
            child.setPivotY(child.getHeight() * 0.5f);
            child.setRotation(0f);
            child.setRotationY(0f);
            child.setTranslationX(0f);
            child.setTranslationY(0f);

            switch (transitionStyle) {
                case Prefs.TRANS_LIQUID_WAVE: {
                    float wave = (float) Math.sin(pos * Math.PI) * child.getHeight() * 0.08f;
                    child.setTranslationY(wave);
                    float s = 1f - clamped * 0.12f;
                    child.setScaleX(s);
                    child.setScaleY(1f + (float) Math.abs(Math.sin(pos * Math.PI)) * 0.06f);
                    child.setAlpha(Math.max(0.2f, 1f - clamped * 0.62f));
                    break;
                }
                case Prefs.TRANS_DEPTH_GLASS: {
                    child.setCameraDistance(w * 10f);
                    child.setRotationY(-pos * 24f);
                    float s = 1f - clamped * 0.22f;
                    child.setScaleX(s);
                    child.setScaleY(s);
                    child.setAlpha(Math.max(0.15f, 1f - clamped * 0.72f));
                    break;
                }
                case Prefs.TRANS_RIPPLE_ZOOM: {
                    float s = Math.max(0.68f, 1f - clamped * 0.26f);
                    child.setScaleX(s);
                    child.setScaleY(s);
                    child.setAlpha(Math.max(0f, 1f - clamped * 0.85f));
                    break;
                }
                case Prefs.TRANS_BUBBLE_CASCADE: {
                    child.setRotation(pos * 9f);
                    child.setTranslationY(clamped * child.getHeight() * 0.065f);
                    float s = 1f - clamped * 0.14f;
                    child.setScaleX(s);
                    child.setScaleY(s);
                    child.setAlpha(Math.max(0.2f, 1f - clamped * 0.65f));
                    break;
                }
                default: {
                    // WATER DROP ELASTIC MORPH! Bulges & stretches smoothly like a droplet sliding across glass
                    float bulge = (float) Math.sin(Math.min(1f, absPos) * Math.PI);
                    child.setScaleX(1f + bulge * 0.11f - clamped * 0.16f);
                    child.setScaleY(1f - bulge * 0.10f - clamped * 0.06f);
                    child.setTranslationY(bulge * child.getHeight() * 0.025f);
                    child.setAlpha(Math.max(0.25f, 1f - clamped * 0.58f));
                    break;
                }
            }
        }
    }
}
