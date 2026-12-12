package com.ksu.phonegames.gles2test

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Renders a rotating RGB triangle through a real ES 2.0 shader program.
 * If this draws, the ES 2.0 pipeline (context, shaders, VBOs, matrices) works.
 */
class TriangleRenderer(private val onInfo: (String) -> Unit) : GLSurfaceView.Renderer {

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 vPosition;
        attribute vec4 vColor;
        varying vec4 vColorVar;
        void main() {
            vColorVar = vColor;
            gl_Position = uMVPMatrix * vPosition;
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        varying vec4 vColorVar;
        void main() {
            gl_FragColor = vColorVar;
        }
    """.trimIndent()

    // Interleaved: x, y, r, g, b per vertex
    private val vertices = floatArrayOf(
        -0.7f, -0.6f, 1.0f, 0.2f, 0.2f,
         0.7f, -0.6f, 0.2f, 1.0f, 0.2f,
         0.0f,  0.8f, 0.2f, 0.4f, 1.0f,
    )

    private val vertexBuffer: FloatBuffer =
        ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply { put(vertices); position(0) }

    private var program = 0
    private var uMvpLoc = 0
    private var aPositionLoc = 0
    private var aColorLoc = 0

    private val projectionM = FloatArray(16)
    private val viewM = FloatArray(16)
    private val rotationM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private val tmpM = FloatArray(16)

    private var angle = 0f

    override fun onSurfaceCreated(gl: GL10, config: EGLConfig?) {
        val vendor = GLES20.glGetString(GL10.GL_VENDOR) ?: "?"
        val rendererName = GLES20.glGetString(GL10.GL_RENDERER) ?: "?"
        val version = GLES20.glGetString(GL10.GL_VERSION) ?: "?"
        Log.i(TAG, "GL_VENDOR=$vendor")
        Log.i(TAG, "GL_RENDERER=$rendererName")
        Log.i(TAG, "GL_VERSION=$version")

        onInfo("GL_VENDOR:   $vendor\nGL_RENDERER: $rendererName\nGL_VERSION:  $version")

        GLES20.glClearColor(0.08f, 0.10f, 0.16f, 1f)

        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        aPositionLoc = GLES20.glGetAttribLocation(program, "vPosition")
        aColorLoc = GLES20.glGetAttribLocation(program, "vColor")

        GLES20.glEnableVertexAttribArray(aPositionLoc)
        GLES20.glEnableVertexAttribArray(aColorLoc)
        Log.i(TAG, "Shader program linked, ES 2.0 pipeline ready")
    }

    override fun onSurfaceChanged(gl: GL10, width: Int, height: Int) {
        Log.i(TAG, "Surface changed: ${width}x$height")
        GLES20.glViewport(0, 0, width, height)
        Matrix.orthoM(projectionM, 0, -1f, 1f, -1f, 1f, 1f, 5f)
        Matrix.setLookAtM(viewM, 0, 0f, 0f, 3f, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        angle = (angle + 1.2f) % 360f
        Matrix.setRotateM(rotationM, 0, angle, 0f, 0f, 1f)
        Matrix.multiplyMM(tmpM, 0, viewM, 0, rotationM, 0)
        Matrix.multiplyMM(mvpM, 0, projectionM, 0, tmpM, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpM, 0)

        vertexBuffer.position(0)
        GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, 20, vertexBuffer)
        vertexBuffer.position(2)
        GLES20.glVertexAttribPointer(aColorLoc, 3, GLES20.GL_FLOAT, false, 20, vertexBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
    }

    private fun buildProgram(vsCode: String, fsCode: String): Int {
        val vs = loadShader(GLES20.GL_VERTEX_SHADER, vsCode)
        val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fsCode)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("Program link failed: $log")
        }
        return prog
    }

    private fun loadShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile failed: $log")
        }
        return shader
    }

    companion object {
        const val TAG = "GLES2Test"
    }
}
