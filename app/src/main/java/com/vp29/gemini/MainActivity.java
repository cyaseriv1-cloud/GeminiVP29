package com.vp29.gemini;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "gemini_vp29_prefs";
    private static final String KEY_API = "api_key";
    private static final String KEY_MODEL = "model_name";
    private static final String DEFAULT_MODEL = "gemini-2.5-flash";
    private static final String[] AVAILABLE_MODELS = {
            "gemini-2.5-flash",
            "gemini-2.5-pro"
    };

    private static final int REQUEST_CAMERA = 1001;
    private static final int REQUEST_GALLERY = 1002;
    private static final int REQUEST_PERMISSIONS = 1003;

    // Tema oscuro puro para pantalla y batería del VP29
    private static final int COLOR_BG = Color.parseColor("#000000");
    private static final int COLOR_SURFACE = Color.parseColor("#18181B");
    private static final int COLOR_USER_BUBBLE = Color.parseColor("#1E3A5F");
    private static final int COLOR_BOT_BUBBLE = Color.parseColor("#1C1C1E");
    private static final int COLOR_ERROR_BUBBLE = Color.parseColor("#3B1515");
    private static final int COLOR_TEXT = Color.parseColor("#F1F5F9");
    private static final int COLOR_MUTED = Color.parseColor("#94A3B8");
    private static final int COLOR_ACCENT = Color.parseColor("#60A5FA");

    private SharedPreferences prefs;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final JSONArray conversationHistory = new JSONArray();

    private LinearLayout messagesContainer;
    private ScrollView chatScrollView;
    private EditText inputEditText;
    private TextView attachmentBadge;
    private TextView statusTitle;
    private Button sendButton;

    private Uri cameraImageUri;
    private Uri pendingImageUri;
    private boolean isSending = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(COLOR_BG);
            window.setNavigationBarColor(COLOR_BG);
            window.getDecorView().setBackgroundColor(COLOR_BG);
        }

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        cleanOldTempPhotos();
        buildDarkUi();

        if (getApiKey().isEmpty()) {
            addMessage("Gemini", "Configura tu API key con el botón ⚙ arriba para empezar.", false, false);
            showSettingsDialog();
        } else {
            addMessage("Gemini", "Listo (" + getModel() + "). Escribe o adjunta una foto.", false, false);
        }
    }

    private void buildDarkUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        // Margen para evitar recortes en las esquinas redondeadas del WATCH VP29
        root.setPadding(dp(10), dp(12), dp(10), dp(10));

        // Barra superior minimalista
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(4), 0, dp(4), dp(6));

        statusTitle = new TextView(this);
        statusTitle.setText("Gemini");
        statusTitle.setTextColor(COLOR_ACCENT);
        statusTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusTitle.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        );
        header.addView(statusTitle, titleParams);

        Button clearBtn = createIconButton("🗑", COLOR_SURFACE, COLOR_MUTED, 32);
        clearBtn.setOnClickListener(v -> clearChat());
        header.addView(clearBtn);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(dp(6), dp(1)));

        Button settingsBtn = createIconButton("⚙", COLOR_SURFACE, COLOR_TEXT, 32);
        settingsBtn.setOnClickListener(v -> showSettingsDialog());
        header.addView(settingsBtn);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // Zona de chat scrollable
        chatScrollView = new ScrollView(this);
        chatScrollView.setBackgroundColor(COLOR_BG);
        chatScrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        chatScrollView.setVerticalScrollBarEnabled(false);

        messagesContainer = new LinearLayout(this);
        messagesContainer.setOrientation(LinearLayout.VERTICAL);
        messagesContainer.setPadding(0, dp(4), 0, dp(8));
        chatScrollView.addView(messagesContainer);

        root.addView(chatScrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // Indicador de foto adjunta (oculto si no hay imagen)
        attachmentBadge = new TextView(this);
        attachmentBadge.setVisibility(View.GONE);
        attachmentBadge.setTextColor(COLOR_ACCENT);
        attachmentBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        attachmentBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        attachmentBadge.setBackground(roundBg(COLOR_SURFACE, 10));
        attachmentBadge.setOnClickListener(v -> {
            pendingImageUri = null;
            attachmentBadge.setVisibility(View.GONE);
        });
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        badgeParams.bottomMargin = dp(4);
        root.addView(attachmentBadge, badgeParams);

        // Barra inferior de entrada (nativa = cero lag)
        LinearLayout inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackground(roundBg(COLOR_SURFACE, 20));
        inputBar.setPadding(dp(6), dp(4), dp(6), dp(4));

        Button photoBtn = createIconButton("📷", COLOR_BG, COLOR_TEXT, 34);
        photoBtn.setOnClickListener(v -> showAttachDialog());
        inputBar.addView(photoBtn);

        inputEditText = new EditText(this);
        inputEditText.setHint("Pregunta...");
        inputEditText.setHintTextColor(COLOR_MUTED);
        inputEditText.setTextColor(COLOR_TEXT);
        inputEditText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        inputEditText.setBackgroundColor(Color.TRANSPARENT);
        inputEditText.setPadding(dp(8), dp(6), dp(8), dp(6));
        inputEditText.setMaxLines(3);
        inputEditText.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        inputBar.addView(inputEditText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ));

        sendButton = createIconButton("➤", COLOR_ACCENT, COLOR_BG, 34);
        sendButton.setOnClickListener(v -> sendCurrentMessage());
        inputBar.addView(sendButton);

        root.addView(inputBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        setContentView(root);
    }

    private Button createIconButton(String symbol, int bgColor, int textColor, int sizeDp) {
        Button btn = new Button(this);
        btn.setText(symbol);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setPadding(0, 0, 0, 0);
        btn.setAllCaps(false);
        btn.setBackground(roundBg(bgColor, sizeDp / 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        btn.setLayoutParams(lp);
        return btn;
    }

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(dp(radiusDp));
        return gd;
    }

    private void showAttachDialog() {
        String[] options = {"Tomar foto", "Galería"};
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Adjuntar imagen")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openCamera();
                    } else {
                        openGallery();
                    }
                })
                .show();
    }

    private void openCamera() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQUEST_PERMISSIONS);
            return;
        }
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this, "No se encontró cámara", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File photoFile = createTempImageFile();
            cameraImageUri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    photoFile
            );
            intent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQUEST_CAMERA);
        } catch (IOException e) {
            Toast.makeText(this, "Error creando archivo de foto", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(Intent.createChooser(intent, "Elegir imagen"), REQUEST_GALLERY);
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir la galería", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSettingsDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(8));

        TextView keyLabel = new TextView(this);
        keyLabel.setText("API Key de Google AI Studio:");
        keyLabel.setTextColor(COLOR_TEXT);
        keyLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        box.addView(keyLabel);

        EditText keyInput = new EditText(this);
        keyInput.setText(getApiKey());
        keyInput.setHint("AIza...");
        keyInput.setSingleLine(true);
        keyInput.setTextColor(COLOR_TEXT);
        keyInput.setHintTextColor(COLOR_MUTED);
        keyInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        box.addView(keyInput);

        int currentModelIdx = 0;
        String currentModel = getModel();
        for (int i = 0; i < AVAILABLE_MODELS.length; i++) {
            if (AVAILABLE_MODELS[i].equals(currentModel)) {
                currentModelIdx = i;
                break;
            }
        }
        final int[] selectedIdx = {currentModelIdx};

        TextView modelLabel = new TextView(this);
        modelLabel.setText("Modelo:");
        modelLabel.setTextColor(COLOR_TEXT);
        modelLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        modelLabel.setPadding(0, dp(10), 0, dp(4));
        box.addView(modelLabel);

        Button modelBtn = new Button(this);
        modelBtn.setAllCaps(false);
        modelBtn.setText(AVAILABLE_MODELS[selectedIdx[0]]);
        modelBtn.setTextColor(COLOR_ACCENT);
        modelBtn.setBackground(roundBg(COLOR_SURFACE, 8));
        modelBtn.setOnClickListener(v -> {
            selectedIdx[0] = (selectedIdx[0] + 1) % AVAILABLE_MODELS.length;
            modelBtn.setText(AVAILABLE_MODELS[selectedIdx[0]]);
        });
        box.addView(modelBtn);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Ajustes Gemini")
                .setView(box)
                .setPositiveButton("Guardar", (dialog, which) -> {
                    String newKey = keyInput.getText().toString().trim();
                    prefs.edit()
                            .putString(KEY_API, newKey)
                            .putString(KEY_MODEL, AVAILABLE_MODELS[selectedIdx[0]])
                            .apply();
                    Toast.makeText(this, "Guardado (" + AVAILABLE_MODELS[selectedIdx[0]] + ")", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void clearChat() {
        while (conversationHistory.length() > 0) {
            conversationHistory.remove(0);
        }
        messagesContainer.removeAllViews();
        pendingImageUri = null;
        attachmentBadge.setVisibility(View.GONE);
        addMessage("Gemini", "Chat limpio (" + getModel() + ").", false, false);
    }

    private void sendCurrentMessage() {
        if (isSending) return;

        String apiKey = getApiKey();
        if (apiKey.isEmpty()) {
            showSettingsDialog();
            return;
        }

        String text = inputEditText.getText().toString().trim();
        Uri imageToSend = pendingImageUri;

        if (text.isEmpty() && imageToSend == null) return;
        if (text.isEmpty()) {
            text = "Resuelve y explica claramente la imagen.";
        }

        // Mostrar mensaje del usuario al instante
        String displayUser = imageToSend != null ? "📷 " + text : text;
        addMessage("Tú", displayUser, true, false);
        inputEditText.setText("");
        pendingImageUri = null;
        attachmentBadge.setVisibility(View.GONE);

        final TextView loadingView = addMessage("Gemini", "Pensando...", false, false);
        final String prompt = text;
        final String model = getModel();

        isSending = true;
        sendButton.setEnabled(false);
        statusTitle.setText("...");

        executor.execute(() -> {
            try {
                String base64Image = null;
                String mimeType = "image/jpeg";
                if (imageToSend != null) {
                    mimeType = resolveMimeType(imageToSend);
                    // Calidad 100% original (sin compresión)
                    base64Image = readUriToBase64(imageToSend);
                }

                String reply = callGeminiApi(apiKey, model, prompt, base64Image, mimeType);
                runOnUiThread(() -> {
                    messagesContainer.removeView(loadingView.getParent() instanceof View
                            ? (View) loadingView.getParent() : loadingView);
                    addMessage("Gemini", reply, false, false);
                    finishSend();
                });
            } catch (Exception e) {
                final String err = e.getMessage() != null ? e.getMessage() : "Error de conexión";
                runOnUiThread(() -> {
                    messagesContainer.removeView(loadingView.getParent() instanceof View
                            ? (View) loadingView.getParent() : loadingView);
                    addMessage("Error", err, false, true);
                    finishSend();
                });
            }
        });
    }

    private void finishSend() {
        isSending = false;
        sendButton.setEnabled(true);
        statusTitle.setText("Gemini");
    }

    private String callGeminiApi(
            String apiKey,
            String model,
            String prompt,
            String base64Image,
            String mimeType
    ) throws Exception {
        // Guardamos solo texto en el historial multi-turno para no reenviar fotos pesadas
        JSONArray requestContents = new JSONArray(conversationHistory.toString());

        JSONArray userParts = new JSONArray();
        userParts.put(new JSONObject().put("text", prompt));
        if (base64Image != null) {
            JSONObject inlineData = new JSONObject()
                    .put("mime_type", mimeType)
                    .put("data", base64Image);
            userParts.put(new JSONObject().put("inline_data", inlineData));
        }
        requestContents.put(new JSONObject()
                .put("role", "user")
                .put("parts", userParts));

        JSONObject body = new JSONObject().put("contents", requestContents);

        String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent?key=" + apiKey;
        URL url = new URL(endpoint);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(45000);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(payload);
        }

        int code = conn.getResponseCode();
        InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
        String responseText = readStream(stream);
        conn.disconnect();

        if (code < 200 || code >= 300) {
            String msg = "HTTP " + code;
            try {
                JSONObject errJson = new JSONObject(responseText);
                msg = errJson.getJSONObject("error").optString("message", msg);
            } catch (Exception ignored) {
            }
            throw new IOException(msg);
        }

        JSONObject json = new JSONObject(responseText);
        JSONArray candidates = json.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            throw new IOException("Sin respuesta de Gemini.");
        }
        JSONArray parts = candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length(); i++) {
            String t = parts.getJSONObject(i).optString("text", "");
            if (!t.isEmpty()) {
                sb.append(t);
            }
        }
        String reply = sb.toString().trim();
        if (reply.isEmpty()) {
            reply = "(Respuesta vacía)";
        }

        // Guardar turno de texto en historial (máx. 10 mensajes para ahorrar RAM)
        conversationHistory.put(new JSONObject()
                .put("role", "user")
                .put("parts", new JSONArray().put(new JSONObject().put("text",
                        base64Image != null ? "[Foto adjunta] " + prompt : prompt))));
        conversationHistory.put(new JSONObject()
                .put("role", "model")
                .put("parts", new JSONArray().put(new JSONObject().put("text", reply))));
        while (conversationHistory.length() > 10) {
            conversationHistory.remove(0);
        }

        return reply;
    }

    private TextView addMessage(String sender, String text, boolean isUser, boolean isError) {
        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPadding(dp(10), dp(7), dp(10), dp(7));
        int bgColor = isError ? COLOR_ERROR_BUBBLE : (isUser ? COLOR_USER_BUBBLE : COLOR_BOT_BUBBLE);
        bubble.setBackground(roundBg(bgColor, 14));

        TextView msgView = new TextView(this);
        msgView.setText(text);
        msgView.setTextColor(COLOR_TEXT);
        msgView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        msgView.setLineSpacing(dp(1), 1.1f);
        msgView.setTextIsSelectable(false);
        bubble.addView(msgView);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.gravity = isUser ? Gravity.END : Gravity.START;
        params.bottomMargin = dp(6);
        if (isUser) {
            params.leftMargin = dp(24);
        } else {
            params.rightMargin = dp(12);
        }
        messagesContainer.addView(bubble, params);

        chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
        return msgView;
    }

    private String resolveMimeType(Uri uri) {
        String mime = getContentResolver().getType(uri);
        return (mime != null && mime.startsWith("image/")) ? mime : "image/jpeg";
    }

    private String readUriToBase64(Uri uri) throws IOException {
        try (InputStream is = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (is == null) throw new IOException("No se pudo leer la imagen.");
            byte[] buf = new byte[8192];
            int len;
            while ((len = is.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        }
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) return "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private File createTempImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        return File.createTempFile("VP29_" + timeStamp + "_", ".jpg", getCacheDir());
    }

    private void cleanOldTempPhotos() {
        File[] files = getCacheDir().listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.getName().startsWith("VP29_") && file.getName().endsWith(".jpg")) {
                file.delete();
            }
        }
    }

    private String getApiKey() {
        return prefs.getString(KEY_API, "").trim();
    }

    private String getModel() {
        return prefs.getString(KEY_MODEL, DEFAULT_MODEL);
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()
        );
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            openCamera();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK) return;

        if (requestCode == REQUEST_CAMERA && cameraImageUri != null) {
            pendingImageUri = cameraImageUri;
            attachmentBadge.setText("📷 Foto lista  ✕");
            attachmentBadge.setVisibility(View.VISIBLE);
        } else if (requestCode == REQUEST_GALLERY && data != null && data.getData() != null) {
            pendingImageUri = data.getData();
            attachmentBadge.setText("🖼 Imagen lista  ✕");
            attachmentBadge.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
