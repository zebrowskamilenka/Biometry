package com.example.biometry;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;

public class ResultActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "BiometryPrefs";
    private static final String KEY_TEMPLATE = "ecg_template";
    private static final String KEY_PROBE_TEMPLATE = "last_probe_template";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        TextView txtResultIcon = findViewById(R.id.txtResultIcon);
        TextView txtResultTitle = findViewById(R.id.txtResultTitle);
        TextView txtResultDescription = findViewById(R.id.txtResultDescription);
        EcgTemplateView ecgTemplateView = findViewById(R.id.ecgTemplateView);
        Button btnHome = findViewById(R.id.btnHome);

        String mode = getIntent().getStringExtra("mode");
        boolean success = getIntent().getBooleanExtra("success", false);

        int resultColor = ContextCompat.getColor(
                this,
                success ? R.color.success : R.color.error
        );

        ecgTemplateView.setVisibility(View.GONE);

        if ("register".equals(mode)) {
            if (success) {
                txtResultIcon.setText("✓");
                txtResultTitle.setText("Wzorzec EKG zapisany");
                txtResultDescription.setText(
                        "Raport został wybrany jako wzorzec biometryczny. " +
                                "Został poprawnie zapisany."
                );
                showReferenceOnly(ecgTemplateView);
            } else {
                txtResultIcon.setText("x");
                txtResultTitle.setText("Wzorzec EKG nie został zapisany");
                txtResultDescription.setText(
                        "Nie udało się wyodrębnić uderzeń serca z pliku PDF."
                );
            }
        } else {
            if (success) {
                txtResultIcon.setText("✓");
                txtResultTitle.setText("Tożsamość potwierdzona");
                txtResultDescription.setText(
                        "Sygnał został poprawnie zweryfikowany. " +
                                "Czerwony: wzorzec, Niebieski: badany sygnał."
                );
            } else {
                txtResultIcon.setText("x");
                txtResultTitle.setText("Tożsamość nie potwierdzona");
                txtResultDescription.setText(
                        "Odmowa dostępu (weryfikacja NEGATYWNA lub brak wzorca). " +
                                "Czerwony: wzorzec, Niebieski: badany sygnał."
                );
            }
            showComparison(ecgTemplateView);
        }

        txtResultIcon.setTextColor(resultColor);
        txtResultTitle.setTextColor(resultColor);
        txtResultDescription.setTextColor(resultColor);

        btnHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
            );
            startActivity(intent);
            finish();
        });
    }

    private void showReferenceOnly(EcgTemplateView view) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        float[] refSamples = parseFloatArray(prefs.getString(KEY_TEMPLATE, null));
        if (refSamples != null && refSamples.length > 1) {
            view.setTemplate(refSamples);
            view.setVisibility(View.VISIBLE);
        }
    }

    private void showComparison(EcgTemplateView view) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        float[] refSamples = parseFloatArray(prefs.getString(KEY_TEMPLATE, null));
        float[] probeSamples = parseFloatArray(prefs.getString(KEY_PROBE_TEMPLATE, null));

        if (refSamples != null && refSamples.length > 1
                && probeSamples != null && probeSamples.length > 1) {
            view.setComparisonTemplates(refSamples, probeSamples);
            view.setVisibility(View.VISIBLE);
        }
    }

    private float[] parseFloatArray(String jsonArrayStr) {
        if (jsonArrayStr == null || jsonArrayStr.isEmpty()) {
            return null;
        }
        try {
            JSONArray arr = new JSONArray(jsonArrayStr);
            float[] samples = new float[arr.length()];
            for (int i = 0; i < arr.length(); i++) {
                samples[i] = (float) arr.getDouble(i);
            }
            return samples;
        } catch (Exception e) {
            return null;
        }
    }
}