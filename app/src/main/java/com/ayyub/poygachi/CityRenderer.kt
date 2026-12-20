package com.ayyub.poygachi

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

class CityRenderer(private val input: DriveInput) : GLSurfaceView.Renderer {
    @Volatile var cameraMode = 0
    @Volatile var speedCallback: ((Float) -> Unit)? = null
    private var program = 0
    private var posHandle = 0
    private var mvpHandle = 0
    private var colorHandle = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mv = FloatArray(16)
    private val mvp = FloatArray(16)
    private val cube: FloatBuffer = ByteBuffer.allocateDirect(CUBE.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(CUBE); position(0) }
    private var carX = 0f
    private var carZ = 0f
    private var heading = 0f
    private var speed = 0f
    private var lastTime = System.nanoTime()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.48f, 0.68f, 0.82f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        val vertex = "attribute vec3 aPos; uniform mat4 uMVP; void main(){ gl_Position=uMVP*vec4(aPos,1.0); }"
        val fragment = "precision mediump float; uniform vec4 uColor; void main(){ gl_FragColor=uColor; }"
        program = GLES20.glCreateProgram().also { p ->
            val vs = shader(GLES20.GL_VERTEX_SHADER, vertex); val fs = shader(GLES20.GL_FRAGMENT_SHADER, fragment)
            GLES20.glAttachShader(p, vs); GLES20.glAttachShader(p, fs); GLES20.glLinkProgram(p)
        }
        posHandle = GLES20.glGetAttribLocation(program, "aPos")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
    }
    private fun shader(type: Int, source: String): Int = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, source); GLES20.glCompileShader(it) }
    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) { GLES20.glViewport(0,0,width,height); Matrix.perspectiveM(projection,0,62f,width.toFloat()/max(1,height),0.1f,350f) }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime(); val dt = min(0.05f, (now-lastTime)/1_000_000_000f); lastTime=now
        val accel = if(input.gas) 22f else 0f
        speed = (speed + (accel - if(input.brake) 42f else 5.5f) * dt).coerceIn(0f, 145f)
        val steer = (if(input.left) 1f else 0f) - (if(input.right) 1f else 0f)
        heading += steer * (0.7f + speed/85f) * dt
        carX += kotlin.math.sin(heading) * speed * dt * 0.075f
        carZ -= kotlin.math.cos(heading) * speed * dt * 0.075f
        speedCallback?.invoke(speed)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val carY = 0.62f
        val fx = kotlin.math.sin(heading); val fz = -kotlin.math.cos(heading)
        when(cameraMode) {
            0 -> Matrix.setLookAtM(view,0,carX-fx*8f,5.0f,carZ-fz*8f,carX,0.7f,carZ,0f,1f,0f)
            1 -> Matrix.setLookAtM(view,0,carX+fx*0.4f,1.75f,carZ+fz*0.4f,carX+fx*18f,1.2f,carZ+fz*18f,0f,1f,0f)
            else -> Matrix.setLookAtM(view,0,carX,15f,carZ+0.5f,carX,0f,carZ,0f,0f,-1f)
        }
        GLES20.glUseProgram(program)
        drawBox(0f,-0.35f,0f,240f,0.5f,240f, floatArrayOf(0.18f,0.39f,0.22f,1f),0f)
        // Cross-city asphalt roads
        drawBox(0f,-0.05f,0f,18f,0.12f,260f,floatArrayOf(0.12f,0.13f,0.15f,1f),0f)
        drawBox(0f,-0.04f,0f,260f,0.12f,18f,floatArrayOf(0.12f,0.13f,0.15f,1f),0f)
        for(i in -12..12) { drawBox(0f,0.025f,i*10f,0.18f,0.025f,4f,floatArrayOf(0.92f,0.88f,0.72f,1f),0f); drawBox(i*10f,0.025f,0f,4f,0.025f,0.18f,floatArrayOf(0.92f,0.88f,0.72f,1f),0f) }
        // Low-poly city blocks
        for(x in -5..5) for(z in -5..5) if(kotlin.math.abs(x)>1 && kotlin.math.abs(z)>1) {
            val h = 5f + ((x*17+z*29+91).let { kotlin.math.abs(it%11) })
            val c = if((x+z)%2==0) floatArrayOf(0.57f,0.61f,0.66f,1f) else floatArrayOf(0.72f,0.65f,0.53f,1f)
            drawBox(x*19f,h/2f,z*19f,8.5f,h,8.5f,c,0f)
        }
        // Player car: black sedan placeholder, aligned to heading
        drawCarPart(carX,carY,carZ,4.3f,0.62f,2.05f,floatArrayOf(0.025f,0.03f,0.04f,1f),heading)
        drawCarPart(carX,carY+0.48f,carZ-0.12f,2.25f,0.72f,1.72f,floatArrayOf(0.055f,0.07f,0.09f,1f),heading)
        // wheels as dark blocks at four corners
        for(dx in listOf(-1.45f,1.45f)) for(dz in listOf(-0.65f,0.65f)) drawCarPart(carX+dx*kotlin.math.cos(heading)-dz*kotlin.math.sin(heading),0.38f,carZ+dx*kotlin.math.sin(heading)+dz*kotlin.math.cos(heading),0.75f,0.48f,0.28f,floatArrayOf(0.008f,0.009f,0.012f,1f),heading)
    }

    private fun drawCarPart(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,rot:Float) {
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.rotateM(model,0,Math.toDegrees(rot.toDouble()).toFloat(),0f,1f,0f); Matrix.scaleM(model,0,sx,sy,sz); draw(color)
    }
    private fun drawBox(x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,color:FloatArray,rot:Float) {
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); if(rot!=0f) Matrix.rotateM(model,0,rot,0f,1f,0f); Matrix.scaleM(model,0,sx,sy,sz); draw(color)
    }
    private fun draw(color:FloatArray) {
        Matrix.multiplyMM(mv,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,mv,0)
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0); GLES20.glUniform4fv(colorHandle,1,color,0)
        cube.position(0); GLES20.glEnableVertexAttribArray(posHandle); GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36); GLES20.glDisableVertexAttribArray(posHandle)
    }

    companion object {
        private val CUBE = floatArrayOf(
            -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
            0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f,
            0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f,
            -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f
        )
    }
}
