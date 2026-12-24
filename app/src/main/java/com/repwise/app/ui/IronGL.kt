package com.repwise.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** One thing to paint this frame. Sizes and places are in dp from the view's top left. */
internal sealed interface IronDraw {
    /** The model between raw iron (0) and finished (12). [heat] 1 is cold, 2 is glowing. */
    data class Solid(val key: String, val shape: Float, val angle: Float, val heat: Float, val al: Float, val x: Float, val y: Float, val size: Float) : IronDraw
    data class Glow(val key: String, val shape: Float, val angle: Float, val al: Float, val x: Float, val y: Float, val size: Float) : IronDraw
    /** The thin outline of the finished piece. */
    data class Outline(val key: String, val al: Float, val x: Float, val y: Float, val size: Float) : IronDraw
}

/** The angle each finished piece looks best from. */
internal fun ironPose(key: String): Float = when (key) { "kb" -> 3.99f; "db" -> 5.782f; "pl" -> 1.82f; else -> 6.65f }

/** The iron in real 3D (approved Dec 24): four small models, lit per pixel. Same as iOS IronMetal.swift. */
@SuppressLint("ViewConstructor")
internal class IronGLView(context: Context) : GLTextureView(context, 3) {
    private val r = Paint3D(context.applicationContext)
    /** Pictures asked for and really painted, to notice a phone that can't keep up. */
    var asked = 0; private set
    val painted get() = r.painted

    init {
        // Sharp enough at a little over 2 pixels per point, and much lighter on phones with very fine screens.
        scale = minOf(1f, 2.25f / context.resources.displayMetrics.density)
        setRenderer(r)
    }

    fun show(list: List<IronDraw>) { r.list = list; asked++; requestRender() }

    private class Model(val n: Int, val shapes: Array<ByteBuffer>, val index: ByteBuffer, val count: Int) {
        companion object {
            private val cache = HashMap<String, Model?>()
            @Synchronized fun get(ctx: Context, k: String): Model? = cache.getOrPut(k) { runCatching { load(ctx, k) }.getOrNull() }

            private fun load(ctx: Context, k: String): Model {
                val b = ctx.assets.open("iron3d/$k.bin").use { it.readBytes() }
                val head = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
                require(b.size > 12 && String(b, 0, 4) == "IRN1")
                val n = head.getInt(4); val f = head.getInt(8)
                require(n in 1..65_535 && f in 1..200_000)
                val raw = ByteArray(f * 6 + SHAPES * 7 * n)
                val z = Inflater(true); z.setInput(b, 12, b.size - 12)
                var at = 0
                while (at < raw.size) { val got = z.inflate(raw, at, raw.size - at); require(got > 0); at += got }
                z.end()
                val d = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                val index = ByteBuffer.allocateDirect(f * 6).order(ByteOrder.nativeOrder())
                for (i in 0 until f) for (j in 0..2) index.putShort(d.getShort((j * f + i) * 2))
                index.position(0)
                val po = f * 6; val ao = po + SHAPES * 6 * n
                val cur = IntArray(3 * n)
                val shapes = Array(SHAPES) { s ->
                    val o = ByteBuffer.allocateDirect(n * 8).order(ByteOrder.nativeOrder())
                    for (i in 0 until n) {
                        for (j in 0..2) { val c = j * n + i; cur[c] += d.getShort(po + (s * 3 * n + c) * 2); o.putShort(cur[c].toShort()) }
                        o.putShort(((raw[ao + s * n + i].toInt() and 255) * 128).toShort())
                    }
                    o.position(0); o
                }
                return Model(n, shapes, index, f * 3)
            }
        }
    }

    /** Reads the models ahead of time, off the main thread. */
    companion object {
        const val SHAPES = 13
        fun preload(ctx: Context, vararg keys: String) = keys.forEach { Model.get(ctx.applicationContext, it) }
    }

    private class Prog(val id: Int) { private val at = HashMap<String, Int>(); fun u(n: String) = at.getOrPut(n) { GLES30.glGetUniformLocation(id, n) } }
    private class Tex(val tex: Int, val fbo: Int, val n: Int)
    private class Up(val shapes: IntArray, val index: Int, val count: Int)

    private class Paint3D(val ctx: Context) : GLSurfaceView.Renderer {
        @Volatile var list: List<IronDraw> = emptyList()
        @Volatile var painted = 0
        private var w = 1; private var h = 1
        private var lit: Prog? = null; private var flat: Prog? = null; private var quadP: Prog? = null
        private var quad = 0
        private val up = HashMap<String, Up?>(); private val outlines = HashMap<String, Tex>()
        private var ga: Tex? = null; private var gb: Tex? = null
        private val density = ctx.resources.displayMetrics.density
        /** Pixels per dp of the surface (it can be a little coarser than the screen). */
        private val px = minOf(density, 2.25f)

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            up.clear(); outlines.clear()
            lit = program(VS, LIT); flat = program(VS, FLAT); quadP = program(QV, QF)
            val b = IntArray(1); GLES30.glGenBuffers(1, b, 0); quad = b[0]
            val q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quad); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 32, q, GLES30.GL_STATIC_DRAW)
            ga = tex(96); gb = tex(96)
        }

        override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) { this.w = w; this.h = h }

        override fun onDrawFrame(gl: GL10?) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, w, h)
            GLES30.glClearColor(0f, 0f, 0f, 0f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glEnable(GLES30.GL_BLEND); GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            for (d in list) when (d) {
                is IronDraw.Solid -> if (d.al > .01f) {
                    val x = (d.x - d.size / 2) * px; val y = h - (d.y + d.size / 2) * px; val s = d.size * px
                    GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
                    // Fading: the depth first, so the back never shows through the front.
                    if (d.al < .99f) { GLES30.glColorMask(false, false, false, false); solid(flat, d.key, d.shape, d.angle, 1f, 1f, x, y, s); GLES30.glColorMask(true, true, true, true) }
                    solid(lit, d.key, d.shape, d.angle, d.heat, d.al, x, y, s)
                }
                is IronDraw.Glow -> if (d.al > .02f) glow(d)
                is IronDraw.Outline -> if (d.al > .01f) outline(d.key)?.let { t -> paint(t.tex, 1, 0f, 0f, floatArrayOf(d.al, d.al * .36f, d.al * .27f, d.al), d.x, d.y, d.size) }
            }
            painted++
        }

        private fun model(k: String): Up? = up.getOrPut(k) {
            val m = Model.get(ctx, k) ?: return@getOrPut null
            val b = IntArray(SHAPES + 1); GLES30.glGenBuffers(b.size, b, 0)
            for (s in 0 until SHAPES) { GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b[s]); GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, m.n * 8, m.shapes[s].duplicate().order(ByteOrder.nativeOrder()), GLES30.GL_STATIC_DRAW) }
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, b[SHAPES]); GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, m.count * 2, m.index.duplicate().order(ByteOrder.nativeOrder()), GLES30.GL_STATIC_DRAW)
            Up(b.copyOf(SHAPES), b[SHAPES], m.count)
        }

        private fun solid(p: Prog?, k: String, shape: Float, angle: Float, heat: Float, al: Float, x: Float, y: Float, size: Float) {
            val m = model(k) ?: return; if (p == null) return
            val s = shape.coerceIn(0f, 12f); val i = minOf(11, s.toInt())
            GLES30.glUseProgram(p.id)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, m.index)
            fun at(b: Int, loc: Int, n: Int) { GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, b); GLES30.glEnableVertexAttribArray(loc); GLES30.glVertexAttribPointer(loc, n, GLES30.GL_SHORT, true, 8, 0) }
            at(m.shapes[i], 0, 4); at(m.shapes[i + 1], 1, 4); at(m.shapes[12], 2, 3)
            GLES30.glUniform1f(p.u("f"), s - i); GLES30.glUniform1f(p.u("ang"), angle); GLES30.glUniform2f(p.u("sc"), 1f, 1f)
            GLES30.glUniform1f(p.u("H"), heat); GLES30.glUniform1f(p.u("al"), al); GLES30.glUniform1f(p.u("X"), s / 12)
            GLES30.glUniform1f(p.u("V"), if (k == "kb") .02f + .98f * s / 12 else s / 12)
            GLES30.glUniform1i(p.u("K"), when (k) { "kb" -> 0; "db" -> 1; "pl" -> 2; else -> 3 })
            GLES30.glViewport(Math.round(x), Math.round(y), Math.round(size), Math.round(size))
            GLES30.glEnable(GLES30.GL_DEPTH_TEST); GLES30.glDepthFunc(GLES30.GL_LEQUAL)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, m.count, GLES30.GL_UNSIGNED_SHORT, 0)
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        }

        /** A texture over a square of the screen (dp), or over the whole target when [size] is 0. */
        private fun paint(t: Int, mode: Int, dx: Float, dy: Float, col: FloatArray, x: Float = 0f, y: Float = 0f, size: Float = 0f, target: Int = 0) {
            val p = quadP ?: return
            GLES30.glDisableVertexAttribArray(1); GLES30.glDisableVertexAttribArray(2)
            GLES30.glUseProgram(p.id)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, quad); GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t)
            GLES30.glUniform1i(p.u("t"), 0); GLES30.glUniform1i(p.u("mode"), mode); GLES30.glUniform2f(p.u("d"), dx, dy); GLES30.glUniform4f(p.u("col"), col[0], col[1], col[2], col[3])
            if (size > 0) { GLES30.glUniform4f(p.u("box"), x * px / w * 2 - 1, 1 - y * px / h * 2, size * px / w, size * px / h); GLES30.glViewport(0, 0, w, h) }
            else { GLES30.glUniform4f(p.u("box"), 0f, 0f, 1f, 1f); GLES30.glViewport(0, 0, target, target) }
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }

        private fun into(t: Tex) { GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, t.fbo) }
        private val none = floatArrayOf(0f, 0f, 0f, 0f)

        private fun shadow(t: Tex, k: String, shape: Float, angle: Float, size: Float) {
            into(t); GLES30.glViewport(0, 0, t.n, t.n); GLES30.glClearColor(0f, 0f, 0f, 0f); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
            val s = t.n * size
            solid(flat, k, shape, angle, 1f, 1f, (t.n - s) / 2, (t.n - s) / 2, s)
        }

        private fun glow(d: IronDraw.Glow) {
            val a = ga ?: return; val b = gb ?: return
            GLES30.glDisable(GLES30.GL_BLEND)
            shadow(a, d.key, d.shape, d.angle, 1 / 1.6f)
            into(b); paint(a.tex, 0, 1f / a.n, 0f, none, target = b.n)
            into(a); paint(b.tex, 0, 0f, 1f / a.n, none, target = a.n)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glEnable(GLES30.GL_BLEND)
            val al = d.al * .95f
            paint(a.tex, 1, 0f, 0f, floatArrayOf(al, al * .27f, al * .12f, al), d.x, d.y, d.size * 1.6f)
        }

        /** Made once per piece, then it's just a picture. */
        private fun outline(k: String): Tex? {
            outlines[k]?.let { return it }
            if (model(k) == null) return null
            val n = 640; val a = tex(n); val b = tex(n)
            GLES30.glDisable(GLES30.GL_BLEND)
            shadow(a, k, 12f, ironPose(k), 1f)
            into(b); paint(a.tex, 2, 1f / n, 1f / n, none, target = n)
            into(a); paint(b.tex, 3, 1f / n, 1f / n, none, target = n)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0); GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glDeleteFramebuffers(1, intArrayOf(b.fbo), 0); GLES30.glDeleteTextures(1, intArrayOf(b.tex), 0)
            return a.also { outlines[k] = it }
        }

        private fun tex(n: Int): Tex {
            val t = IntArray(1); GLES30.glGenTextures(1, t, 0); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, t[0])
            GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, n, n)
            for (k in intArrayOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, k, GLES30.GL_LINEAR)
            for (k in intArrayOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T)) GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, k, GLES30.GL_CLAMP_TO_EDGE)
            val f = IntArray(1); GLES30.glGenFramebuffers(1, f, 0); GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, f[0])
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, t[0], 0)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            return Tex(t[0], f[0], n)
        }

        private fun program(vs: String, fs: String): Prog? {
            fun shader(type: Int, src: String): Int? {
                val s = GLES30.glCreateShader(type); GLES30.glShaderSource(s, src); GLES30.glCompileShader(s)
                val ok = IntArray(1); GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
                if (ok[0] == 0) { android.util.Log.e("Iron3D", GLES30.glGetShaderInfoLog(s)); return null }
                return s
            }
            val v = shader(GLES30.GL_VERTEX_SHADER, vs) ?: return null; val f = shader(GLES30.GL_FRAGMENT_SHADER, fs) ?: return null
            val p = GLES30.glCreateProgram()
            GLES30.glAttachShader(p, v); GLES30.glAttachShader(p, f)
            listOf("a", "b", "r").forEachIndexed { i, n -> GLES30.glBindAttribLocation(p, i, n) }
            GLES30.glLinkProgram(p)
            return Prog(p)
        }
    }
}

// The light and the shapes, exactly as in the approved preview.
private const val VS = """#version 300 es
in vec4 a,b;in vec3 r;uniform float f,ang;uniform vec2 sc;out vec3 w,q,p0;out float ao;
vec2 ro(vec2 v,float t){float c=cos(t),s=sin(t);return vec2(v.x*c-v.y*s,v.x*s+v.y*c);}
vec3 W(vec3 p){p.xz=ro(p.xz,-ang);p.yz=ro(p.yz,-.12);return p;}
void main(){q=mix(a.xyz,b.xyz,f)*1.7;p0=r*1.7;ao=mix(a.w,b.w,f);w=W(q)/.94;float k=6./(6.-w.z);gl_Position=vec4(w.xy*6./1.475*sc,-w.z*1.2,6.-w.z);}"""

private const val LIT = """#version 300 es
precision highp float;in vec3 w,q,p0;in float ao;uniform float H,V,ang,X,al;uniform int K;out vec4 o;const vec3 RED=vec3(.80,.085,.165),STEEL=vec3(.50,.50,.55);
vec2 ro(vec2 v,float t){float c=cos(t),s=sin(t);return vec2(v.x*c-v.y*s,v.x*s+v.y*c);}
float st(float a,float x){float e=max(fwidth(x),.004);return smoothstep(a-e,a+e,x);}
float sm(float a,float b,float k){float h=max(k-abs(a-b),0.)/k;return min(a,b)-h*h*k*.25;}
float bx(float x,float y,float e){vec2 d=vec2(x,y)+e;return min(max(d.x,d.y),0.)+length(max(d,0.))-e;}
float cyl(vec3 p,float r,float h,float e){return bx(length(p.yz)-r,abs(p.x)-h,e);}
float hx(vec2 p,float r){const vec3 k=vec3(-.8660254,.5,.5773503);p=abs(p);p-=2.*min(dot(k.xy,p),0.)*k.xy;p-=vec2(clamp(p.x,-k.z*r,k.z*r),r);return length(p)*sign(p.y);}
float sg(vec3 p,vec3 a,vec3 b){vec3 q=p-a,c=b-a;return length(q-c*clamp(dot(q,c)/dot(c,c),0.,1.));}
float rb(vec3 p,vec3 b,float r){vec3 q=abs(p)-b+r;return length(max(q,0.))+min(max(q.x,max(q.y,q.z)),0.)-r;}
float hm(vec3 p){vec3 q=p*2.7;return sin(q.x+1.7*sin(q.y*1.3))*sin(q.y*1.1+1.3*sin(q.z))*sin(q.z*1.2+q.x*.7);}
float fg(vec3 p,float V){p.y+=.12;float r=pow(1.-V,1.3);float b=mix(length(p+vec3(0,.3,0))-.74,rb(p+vec3(0,.3,0),vec3(.92,.58,.66),.16),1.-smoothstep(0.,.75,V));
b=-sm(-b,p.y+.92,.08);vec3 h=p-vec3(0,mix(-.30,.52,smoothstep(.1,.9,V)),0);h.y*=.92;float t=length(vec2(length(h.xy)-.46,h.z))-mix(.24,.125,V);
float d=sm(b,t,mix(.42,.16,V));if(r>.001)d+=r*(.13*hm(p)+.035*hm(p*2.6+1.));return d*mix(.55,.95,V);}
float db(vec3 p){p.xy=ro(p.xy,.42);float h=cyl(p,.12,.8,.03);vec3 q=vec3(abs(p.x)-.86,p.yz);h=min(h,bx(hx(q.zy,.55),abs(q.x)-.33,.10));
return min(h,cyl(q+vec3(.37,0,0),.24,.05,.03));}
float hd(vec3 p){p.y+=.05;vec3 q=vec3(abs(p.x),p.yz);float d=cyl(p-vec3(0,-.62,0),.17,.60,.05);d=min(d,cyl(q-vec3(.66,-.62,0),.23,.06,.04));
d=min(d,sg(q,vec3(.70,-.62,0),vec3(.10,.62,0))-.075);return min(d,length(vec2(length(p.xy-vec2(0,.80))-.21,p.z))-.075);}
float pl(vec3 p,float s){float E=smoothstep(0.,1.,s),g=mix(.76,1.,E),h=mix(.52,.09,E);p.y+=.38*(1.-E);p/=g;p.xz=ro(p.xz,.6);p.xy=ro(p.xy,.2);
float l=length(p.xy),w=abs(p.z),d=bx(l-1.02,w-h,.04);d=min(d,length(vec2(l-.94,max(w-(h-.09),0.)))-.15);d=min(d,bx(l-.34,w-h-.06,.04));
d=-sm(-d,-(mix(-.2,.13,smoothstep(.35,.85,s))-l),.03);float a=mod(atan(p.y,p.x),2.0944)-1.0472;
d=-sm(-d,sg(vec3(l*vec2(cos(a),sin(a)),0),vec3(.6,-.2,0),vec3(.6,.2,0))-mix(-.2,.1,smoothstep(.45,.95,s)),.04);return (d+(E<1.?(1.-E)*.10*hm(p):0.))*g;}
float map(vec3 p){if(K==0)return fg(p,V);float M=K==2?smoothstep(0.,.35,X):X*X*(3.-2.*X),d=0.,m=0.;if(M<1.)d=fg(p,.02)*(1.-M);
if(M>0.)d+=M*(K==1?db(p):K==2?pl(p,X):hd(p));if(K!=2)d+=sin(3.14159*M)*.06*sin(5.*p.x+1.)*sin(5.*p.y+2.);return d;}
vec3 fin(vec3 p){if(K==0)return mix(RED,STEEL,st(.415,p.y));if(K==1){p.xy=ro(p.xy,.42);return mix(STEEL,RED,st(.51,abs(p.x)));
}if(K==2)return mix(STEEL,RED,st(.34,length(p)));return mix(RED,STEEL,st(-.41,p.y));}
float env(vec3 r){float e=.10+.40*smoothstep(.6,1.,r.z)*(.75+.5*r.x+.4*r.y)+.42*smoothstep(-.5,.9,r.y);e+=1.7*smoothstep(.55,1.,r.y+.25*r.x);
e+=.95*smoothstep(.13,.0,abs(r.x-.62)-.08)*smoothstep(-.7,.1,r.y);e+=.5*smoothstep(.15,.0,abs(r.x+.75)-.05);return e;}
void main(){vec2 e=vec2(1,-1)*.0025;vec3 N=e.xyy*map(q+e.xyy)+e.yyx*map(q+e.yyx)+e.yxy*map(q+e.yxy)+e.xxx*map(q+e.xxx);N.xz=ro(N.xz,-ang);N.yz=ro(N.yz,-.12);
N=normalize(N);vec3 rd=normalize(w-vec3(0,0,6)),r=reflect(rd,N);
vec3 m=mix(vec3(.27,.23,.24),fin(p0),K==0?smoothstep(.15,.95,V+.25*sin(q.x*3.+q.y*4.)*(1.-V)):V*V*(3.-2.*V));
float h=clamp(H,0.,1.),x=max(H-1.,0.);m=mix(STEEL*.9,m,h);float fc=max(dot(N,-rd),0.),k=pow(1.-fc,4.),v=env(r);
vec3 c=m*(v*1.05+.10)*mix(.42,1.,ao)+vec3(1.,.93,.94)*(smoothstep(1.2,2.3,v)*.55+k*.35*v);float wh=pow(fc,2.5)*mix(.35,1.,ao);
vec3 hot=mix(vec3(.62,.03,.02),vec3(1.35,.33,.05),wh)+vec3(.75,.55,.12)*pow(fc,7.)*ao*ao;c=mix(c,hot+c*.30+vec3(1.,.8,.5)*smoothstep(1.3,2.3,v)*.45,x*.92);c=c/(1.+.22*c);
o=vec4(pow(max(c,vec3(0)),vec3(.82)),1)*al;}"""

private const val FLAT = """#version 300 es
precision highp float;out vec4 o;void main(){o=vec4(1);}"""

private const val QV = """#version 300 es
in vec2 a;out vec2 u;uniform vec4 box;void main(){u=a*.5+.5;gl_Position=vec4(a*box.zw+box.xy,0,1);}"""

private const val QF = """#version 300 es
precision highp float;in vec2 u;uniform sampler2D t;uniform vec2 d;uniform int mode;uniform vec4 col;out vec4 o;
void main(){if(mode==0){float s=0.,w=0.;for(int i=-8;i<=8;i++){float g=exp(-float(i*i)/26.);s+=texture(t,u+d*float(i)).r*g;w+=g;}o=vec4(s/w);}
else if(mode==1)o=col*texture(t,u).r;else if(mode==2){float a=1.,b=0.;for(int i=0;i<20;i++){float g=float(i)*.31416;float v=texture(t,u+d*vec2(cos(g),sin(g))*2.2).r;
a=min(a,v);b=max(b,v);}o=vec4(b-a);}
else{float e=texture(t,u).r,g=0.;for(int i=0;i<24;i++){float z=float(i)*.7,q=float(i)*.55+1.;g+=texture(t,u+d*vec2(cos(z),sin(z))*q).r/24.;}o=vec4(min(1.,e*.8+g*.9));}}"""
