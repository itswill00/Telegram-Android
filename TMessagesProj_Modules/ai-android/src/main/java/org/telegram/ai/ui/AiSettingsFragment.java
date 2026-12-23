/*
 * This file is part of MCGram (Unofficial Telegram MCP), a fork of Telegram for Android.
 * Licensed under the GNU GPL v2 or later. See the repository LICENSE file.
 */
package org.telegram.ai.ui;

import android.app.Activity;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.telegram.ai.AiRuntime;
import org.telegram.ai.core.AiConfig;
import org.telegram.ai.core.AiEventListener;
import org.telegram.ai.core.AiMessage;
import org.telegram.ai.core.AiProviders;
import org.telegram.ai.core.AiRequest;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

/** BYOK provider settings, native Telegram style. */
public final class AiSettingsFragment extends UniversalFragment {
    private static final int ID_PROVIDER_OPENAI = 1;
    private static final int ID_PROVIDER_ANTHROPIC = 2;
    private static final int ID_PROVIDER_GEMINI = 3;
    private static final int ID_MODEL = 4;
    private static final int ID_BASE_URL = 5;
    private static final int ID_API_KEY = 6;
    private static final int ID_TEST = 7;
    private static final int ID_OPEN = 8;
    private AiRuntime runtime;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        runtime = AiRuntime.get(ApplicationLoader.applicationContext);
        return super.onFragmentCreate();
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return "MCGram Assistant";
    }

    @Override
    public void onResume() {
        super.onResume();
        if (listView != null) {
            listView.adapter.update(false);
        }
    }

    private void refresh() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        String provider = runtime.getConfig().getProvider();
        items.add(UItem.asHeader("MCGram Assistant · BYOK"));
        items.add(UItem.asRadio(ID_PROVIDER_OPENAI, "OpenAI-compatible").setChecked(AiConfig.PROVIDER_OPENAI.equals(provider)));
        items.add(UItem.asRadio(ID_PROVIDER_ANTHROPIC, "Anthropic").setChecked(AiConfig.PROVIDER_ANTHROPIC.equals(provider)));
        items.add(UItem.asRadio(ID_PROVIDER_GEMINI, "Google Gemini").setChecked(AiConfig.PROVIDER_GEMINI.equals(provider)));
        items.add(UItem.asShadow("OpenAI-compatible juga mendukung OpenRouter, Groq, DeepSeek, Together, Ollama, dan LM Studio lewat Base URL. API key disimpan terenkripsi di Android Keystore dan hanya dikirim ke provider yang kamu pilih."));

        items.add(UItem.asHeader("Model & Endpoint"));
        items.add(UItem.asButton(ID_MODEL, "Model", runtime.getConfig().getModel(provider)));
        items.add(UItem.asButton(ID_BASE_URL, "Base URL", runtime.getConfig().getBaseUrl(provider)));
        boolean hasKey = runtime.getConfig().hasKey(provider);
        items.add(UItem.asButton(ID_API_KEY, "API key", hasKey ? "Set · tap to replace" : "Not set · tap to add"));
        items.add(UItem.asShadow("Kunci API tidak pernah masuk log, activity log, atau MCP server. Kamu bisa menghapusnya dengan mengosongkan field API key."));

        items.add(UItem.asHeader("Connection"));
        items.add(UItem.asButton(ID_TEST, "Test connection"));
        items.add(UItem.asButton(ID_OPEN, "Open MCGram Assistant"));
        items.add(UItem.asShadow("Test connection mengirim satu pesan singkat ke provider. Konten chat tidak dikirim saat tes."));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_PROVIDER_OPENAI:
                runtime.getConfig().setProvider(AiConfig.PROVIDER_OPENAI);
                refresh();
                break;
            case ID_PROVIDER_ANTHROPIC:
                runtime.getConfig().setProvider(AiConfig.PROVIDER_ANTHROPIC);
                refresh();
                break;
            case ID_PROVIDER_GEMINI:
                runtime.getConfig().setProvider(AiConfig.PROVIDER_GEMINI);
                refresh();
                break;
            case ID_MODEL:
                editModel();
                break;
            case ID_BASE_URL:
                editBaseUrl();
                break;
            case ID_API_KEY:
                editApiKey();
                break;
            case ID_TEST:
                testConnection();
                break;
            case ID_OPEN:
                presentFragment(new AiAssistantFragment());
                break;
            default:
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private EditText dialogEdit(Activity activity, String text, int inputType) {
        EditText edit = new EditText(activity);
        edit.setInputType(inputType);
        edit.setSingleLine(true);
        edit.setText(text);
        edit.setSelection(edit.getText().length());
        edit.setTextColor(Theme.getColor(Theme.key_dialogTextBlack));
        return edit;
    }

    private FrameLayout wrap(Activity activity, EditText edit) {
        FrameLayout container = new FrameLayout(activity);
        int pad = AndroidUtilities.dp(21);
        container.setPadding(pad, AndroidUtilities.dp(8), pad, 0);
        container.addView(edit, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return container;
    }

    private void editModel() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        String provider = runtime.getConfig().getProvider();
        EditText edit = dialogEdit(activity, runtime.getConfig().getModel(provider), InputType.TYPE_CLASS_TEXT);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Model");
        builder.setMessage("Model ID untuk " + AiConfig.providerLabel(provider) + ". Contoh default: " + AiConfig.defaultModel(provider));
        builder.setView(wrap(activity, edit));
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Save", (d, w) -> {
            String value = edit.getText().toString().trim();
            runtime.getConfig().setModel(provider, value.isEmpty() ? AiConfig.defaultModel(provider) : value);
            refresh();
        });
        builder.show();
    }

    private void editBaseUrl() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        String provider = runtime.getConfig().getProvider();
        EditText edit = dialogEdit(activity, runtime.getConfig().getBaseUrl(provider), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Base URL");
        builder.setMessage("Endpoint API untuk " + AiConfig.providerLabel(provider) + ". Kosongkan untuk default: " + AiConfig.defaultBaseUrl(provider));
        builder.setView(wrap(activity, edit));
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Save", (d, w) -> {
            String value = edit.getText().toString().trim();
            runtime.getConfig().setBaseUrl(provider, value.isEmpty() ? AiConfig.defaultBaseUrl(provider) : value);
            refresh();
        });
        builder.show();
    }

    private void editApiKey() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        String provider = runtime.getConfig().getProvider();
        EditText edit = dialogEdit(activity, "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setHint(runtime.getConfig().hasKey(provider) ? "Enter new key, or leave empty to remove" : "Paste API key");
        edit.setHintTextColor(Theme.getColor(Theme.key_dialogEmptyText));
        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("API key · " + AiConfig.providerLabel(provider));
        builder.setMessage("Disimpan terenkripsi di Android Keystore. Kosongkan lalu Save untuk menghapus key.");
        builder.setView(wrap(activity, edit));
        builder.setNegativeButton("Cancel", null);
        builder.setPositiveButton("Save", (d, w) -> {
            try {
                runtime.getKeys().setKey(provider, edit.getText().toString());
                Toast.makeText(activity, runtime.getConfig().hasKey(provider) ? "API key saved" : "API key removed", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(activity, "Unable to protect API key", Toast.LENGTH_LONG).show();
            }
            refresh();
        });
        builder.show();
    }

    private void testConnection() {
        Activity activity = getParentActivity();
        if (activity == null) {
            return;
        }
        String provider = runtime.getConfig().getProvider();
        String key = runtime.getKeys().getKey(provider);
        if (key.isEmpty()) {
            Toast.makeText(activity, "Set an API key first.", Toast.LENGTH_LONG).show();
            return;
        }
        AiConfig config = new AiConfig();
        config.provider = provider;
        config.apiKey = key;
        config.model = runtime.getConfig().getModel(provider);
        config.baseUrl = runtime.getConfig().getBaseUrl(provider);
        config.maxTokens = 32;
        config.temperature = 0.0;
        final Activity parent = activity;
        Toast.makeText(parent, "Testing " + AiConfig.providerLabel(provider) + "…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            AiRequest request = new AiRequest(config.model, Collections.singletonList(new AiMessage("user", "Reply with OK.")), 32, 0.0);
            AiProviders.create(provider).stream(config, request, new AtomicBoolean(false), new AiEventListener() {
                @Override
                public void onDelta(String delta) {
                }

                @Override
                public void onComplete(String fullText) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!parent.isFinishing()) {
                            Toast.makeText(parent, "Connection OK: " + (fullText == null || fullText.trim().isEmpty() ? "(empty reply)" : fullText.trim()), Toast.LENGTH_LONG).show();
                        }
                    });
                }

                @Override
                public void onError(String message) {
                    AndroidUtilities.runOnUIThread(() -> {
                        if (!parent.isFinishing()) {
                            Toast.makeText(parent, "Connection failed: " + message, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            });
        }, "mcgram-ai-test").start();
    }
}
