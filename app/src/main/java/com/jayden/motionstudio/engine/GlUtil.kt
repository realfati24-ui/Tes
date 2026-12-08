package com.jayden.motionstudio.engine

import android.opengl.GLES20

object GlUtil {
    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val st = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(s)
            GLES20.glDeleteShader(s)
            throw IllegalStateException("Compile shader gagal:\n$log")
        }
        return s
    }

    /** Compile + link. Melempar IllegalStateException berisi log lengkap jika gagal. */
    fun link(vertexSrc: String, fragmentSrc: String): Int {
        val v = compile(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val f = try { compile(GLES20.GL_FRAGMENT_SHADER, fragmentSrc) } catch (e: Throwable) {
            GLES20.glDeleteShader(v); throw e
        }
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v); GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(v); GLES20.glDeleteShader(f)
        val st = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, st, 0)
        if (st[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(p)
            GLES20.glDeleteProgram(p)
            throw IllegalStateException("Link program gagal:\n$log")
        }
        return p
    }
}
