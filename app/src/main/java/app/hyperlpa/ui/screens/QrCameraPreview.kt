package app.hyperlpa.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.hardware.display.DisplayManager
import android.media.Image
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.Trace
import android.util.Size
import android.view.Surface
import android.view.TextureView
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

internal class QrCameraPreview(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    var onTorchChanged: (Boolean?) -> Unit = {}
    var onCameraError: () -> Unit = {}
    var onResult: (String?) -> Unit = {}

    private var hostStarted = false
    private var active = false
    private var session: QrSession? = null
    private var previewSize: Size? = null
    private var sensorDegrees = 0
    @Volatile private var displayDegrees = 0
    private var firstFrame = true
    @Volatile private var scanEnabled = false

    init {
        surfaceTextureListener = this
    }

    fun update(active: Boolean, interactive: Boolean) {
        val activeChanged = this.active != active
        val analysisChanged = scanEnabled != interactive
        this.active = active
        scanEnabled = interactive
        keepScreenOn = active
        if (activeChanged || analysisChanged) session?.setCaptureState(active, interactive)
        if (activeChanged) startIfReady()
    }

    fun setHostStarted(started: Boolean) {
        hostStarted = started
        if (started) startIfReady() else stop()
    }

    fun toggleTorch() {
        if (active) session?.toggleTorch()
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) = startIfReady()

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = updateTransform()

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        stop()
        worker.post { texture.release() }
        return false
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (firstFrame) {
            Trace.beginSection("QR camera first preview frame")
            firstFrame = false
            Trace.endSection()
        }
    }

    private fun startIfReady() {
        if (!hostStarted || !active || session != null || !isAvailable) return
        val texture = surfaceTexture ?: return
        firstFrame = true
        session = QrSession(texture, scanEnabled).also { it.start() }
    }

    private fun stop() {
        val previous = session ?: return
        session = null
        previous.stop()
        onTorchChanged(null)
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == display?.displayId) updateDisplayRotation()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateDisplayRotation()
        context.getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, main)
    }

    override fun onDetachedFromWindow() {
        context.getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        super.onDetachedFromWindow()
    }

    private fun updateDisplayRotation() {
        val degrees = when (display?.rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        if (displayDegrees != degrees) {
            displayDegrees = degrees
            updateTransform()
        }
    }

    private fun updateTransform() {
        val source = previewSize ?: return
        if (width == 0 || height == 0) return
        // Camera2 already orients the TextureView producer buffer to the natural display.
        val naturalWidth = if (sensorDegrees % 180 == 0) source.width else source.height
        val naturalHeight = if (sensorDegrees % 180 == 0) source.height else source.width
        val sideways = displayDegrees % 180 != 0
        val rotatedWidth = if (sideways) naturalHeight else naturalWidth
        val rotatedHeight = if (sideways) naturalWidth else naturalHeight
        val scale = maxOf(width.toFloat() / rotatedWidth, height.toFloat() / rotatedHeight)
        setTransform(Matrix().apply {
            setTranslate(-width / 2f, -height / 2f)
            postScale(naturalWidth.toFloat() / width, naturalHeight.toFloat() / height)
            postRotate(-displayDegrees.toFloat())
            postScale(scale, scale)
            postTranslate(width / 2f, height / 2f)
        })
    }

    private inner class QrSession(
        private val texture: SurfaceTexture,
        private var analysing: Boolean,
    ) {
        private var device: CameraDevice? = null
        private var capture: CameraCaptureSession? = null
        private var request: CaptureRequest.Builder? = null
        private var previewSurface: Surface? = null
        private var analysisReader: ImageReader? = null
        private var closed = false
        private var running = true
        private var canFlash = false
        private var torchOn = false
        private var decoding = false
        private var nextDecodeTime = 0L
        private var delivered = false
        private val scanner = lazy {
            BarcodeScanning.getClient(
                BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
            )
        }

        @SuppressLint("MissingPermission")
        fun start() {
            worker.post {
                runCatching {
                    val manager = checkNotNull(context.applicationContext.getSystemService(CameraManager::class.java))
                    val cameraId = manager.cameraIdList.first { id ->
                        manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                            CameraCharacteristics.LENS_FACING_BACK
                    }
                    val characteristics = manager.getCameraCharacteristics(cameraId)
                    val outputs = checkNotNull(characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP))
                    val preview = chooseSize(outputs.getOutputSizes(SurfaceTexture::class.java), 960, 720)
                    val analysis = chooseSize(outputs.getOutputSizes(ImageFormat.YUV_420_888), 640, 480)
                    val sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
                    canFlash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                    texture.setDefaultBufferSize(preview.width, preview.height)
                    previewSurface = Surface(texture)
                    analysisReader = ImageReader.newInstance(analysis.width, analysis.height, ImageFormat.YUV_420_888, 3)
                        .apply { setOnImageAvailableListener({ analyse(it, (sensorOrientation - displayDegrees + 360) % 360) }, worker) }
                    onMain {
                        previewSize = preview
                        sensorDegrees = sensorOrientation
                        updateTransform()
                    }
                    manager.openCamera(cameraId, workerExecutor, object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            if (closed) {
                                camera.close()
                                return
                            }
                            device = camera
                            configure(camera, characteristics)
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            camera.close()
                            fail()
                        }

                        override fun onError(camera: CameraDevice, error: Int) = onDisconnected(camera)
                    })
                }.onFailure { fail() }
            }
        }

        private fun configure(camera: CameraDevice, characteristics: CameraCharacteristics) {
            runCatching {
                val surfaces = listOf(checkNotNull(previewSurface), checkNotNull(analysisReader).surface)
                request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                    addTarget(surfaces.first())
                    if (characteristics.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES)
                            ?.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) == true
                    ) {
                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                    }
                }
                camera.createCaptureSession(SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    surfaces.map(::OutputConfiguration),
                    workerExecutor,
                    object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            if (closed) {
                                session.close()
                                return
                            }
                            capture = session
                            if (running) repeatRequest()
                            if (canFlash && !closed) onMain { onTorchChanged(torchOn) }
                        }

                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            session.close()
                            fail()
                        }
                    },
                ))
            }.onFailure { fail() }
        }

        fun setCaptureState(previewEnabled: Boolean, analysisEnabled: Boolean) {
            worker.post {
                if (closed || (running == previewEnabled && analysing == analysisEnabled)) return@post
                running = previewEnabled
                analysing = analysisEnabled
                if (running) repeatRequest() else runCatching { capture?.stopRepeating() }
            }
        }

        fun toggleTorch() {
            worker.post {
                if (closed || !canFlash || !running || capture == null) return@post
                torchOn = !torchOn
                repeatRequest()
                val state = torchOn
                if (!closed) onMain { onTorchChanged(state) }
            }
        }

        private fun repeatRequest() {
            val session = capture ?: return
            val builder = request ?: return
            runCatching {
                analysisReader?.surface?.let { surface ->
                    if (analysing) builder.addTarget(surface) else builder.removeTarget(surface)
                }
                builder.set(CaptureRequest.FLASH_MODE, if (torchOn) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF)
                session.setRepeatingRequest(builder.build(), null, worker)
            }.onFailure { fail() }
        }

        private fun analyse(reader: ImageReader, rotation: Int) {
            if (closed) return
            val image = reader.acquireLatestImage() ?: return
            val now = SystemClock.elapsedRealtime()
            if (!running || !scanEnabled || delivered || decoding || now < nextDecodeTime) {
                image.close()
                return
            }
            nextDecodeTime = now + 100L
            decoding = true
            decoder.execute {
                val result = runCatching {
                    Tasks.await(scanner.value.process(InputImage.fromMediaImage(image, rotation))).firstOrNull()
                }
                worker.post { finishAnalysis(image, result) }
            }
        }

        private fun finishAnalysis(image: Image, result: Result<Barcode?>) {
            image.close()
            decoding = false
            if (closed) {
                releaseAnalysis()
            } else if (running && scanEnabled && (result.isFailure || result.getOrNull() != null)) {
                delivered = true
                onMain {
                    if (scanEnabled) onResult(result.getOrNull()?.rawValue)
                    else worker.post { delivered = false }
                }
            }
        }

        fun stop() {
            worker.post { close() }
        }

        private fun fail() {
            if (closed) return
            close()
            onMain { onCameraError() }
        }

        private fun close() {
            if (closed) return
            closed = true
            analysisReader?.setOnImageAvailableListener(null, null)
            capture?.close()
            device?.close()
            previewSurface?.release()
            if (!decoding) releaseAnalysis()
        }

        private fun releaseAnalysis() {
            analysisReader?.close()
            analysisReader = null
            if (scanner.isInitialized()) scanner.value.close()
        }

        private fun onMain(action: () -> Unit) {
            main.post { if (session === this) action() }
        }
    }

    companion object {
        private val main = Handler(Looper.getMainLooper())
        private val worker by lazy { Handler(HandlerThread("HyperLPA QR camera").apply { start() }.looper) }
        private val workerExecutor = Executor { worker.post(it) }
        private val decoder = Dispatchers.IO.limitedParallelism(1).asExecutor()

        private fun chooseSize(sizes: Array<Size>, targetWidth: Int, targetHeight: Int): Size {
            val targetArea = targetWidth * targetHeight
            val normalSizes = sizes.filter { it.width >= 320 && it.height >= 240 }
            val candidates = normalSizes.ifEmpty { sizes.toList() }
            return candidates.filter { it.width * it.height <= targetArea }.maxByOrNull { it.width * it.height }
                ?: candidates.minBy { it.width * it.height }
        }
    }
}
