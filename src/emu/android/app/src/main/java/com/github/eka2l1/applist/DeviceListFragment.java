/*
 * Copyright (c) 2020 EKA2L1 Team
 * Copyright (c) 2026 N-Gage Play Contributors
 *
 * This file is part of EKA2L1 project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */

package com.github.eka2l1.applist;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.text.Html;
import android.text.InputType;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.documentfile.provider.DocumentFile;
import androidx.fragment.app.Fragment;

import com.github.eka2l1.R;
import com.github.eka2l1.emu.Emulator;
import com.github.eka2l1.ngage.NGageFileStaging;
import com.github.eka2l1.util.AppUtils;
import com.github.eka2l1.util.FileUtils;
import com.skydoves.expandablelayout.ExpandableLayout;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;

import io.reactivex.Completable;
import io.reactivex.Single;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.CompositeDisposable;
import io.reactivex.observers.DisposableCompletableObserver;
import io.reactivex.observers.DisposableSingleObserver;
import io.reactivex.schedulers.Schedulers;

import static com.github.eka2l1.emu.Constants.KEY_RESTART;

public class DeviceListFragment extends Fragment {
    private enum INSTALL_MODE {ARCHIVE, DEVICE_DUMP, FIRMWARE}

    private INSTALL_MODE mode = INSTALL_MODE.ARCHIVE;
    private LinearLayout llArchive;
    private LinearLayout llRpkg;
    private TextView tvArchive;
    private TextView tvRPKG;
    private TextView tvROM;
    private TextView tvVPL;
    private TextView tvRPKGNote;
    private CheckBox cbIsolateDrives;

    private String selectedArchivePath;
    private String selectedRomPath;
    private String selectedRpkgPath;
    private String selectedVplPath;
    private String selectedVplFolderPath;
    private String selectedVplFileName;

    private boolean archiveSet, firmwareSet, rpkgSet, romSet, needRpkg;
    private ArrayAdapter<String> deviceAdapter;
    private final CompositeDisposable disposables = new CompositeDisposable();

    private final ActivityResultLauncher<String[]> openArchiveLauncher = registerForActivityResult(
            FileUtils.getFilePicker(),
            this::onArchiveResult);
    private final ActivityResultLauncher<String[]> openVplLauncher = registerForActivityResult(
            FileUtils.getFilePicker(),
            this::onVPLResult);
    private final ActivityResultLauncher<Void> openVplFolderLauncher = registerForActivityResult(
            FileUtils.getDirPicker(),
            this::onVPLFolderResult);
    private final ActivityResultLauncher<String[]> openRpkgLauncher = registerForActivityResult(
            FileUtils.getFilePicker(),
            this::onRpkgResult);
    private final ActivityResultLauncher<String[]> openRomLauncher = registerForActivityResult(
            FileUtils.getFilePicker(),
            this::onRomResult);

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_devicelist, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setHasOptionsMenu(true);
        ActionBar actionBar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setTitle(R.string.devices);
        }

        Emulator.ensureNativeStarted();

        llArchive = view.findViewById(R.id.ll_archive);
        LinearLayout llFirmware = view.findViewById(R.id.ll_firmware);
        LinearLayout llRom = view.findViewById(R.id.ll_rom);
        llRpkg = view.findViewById(R.id.ll_rpkg);

        tvArchive = view.findViewById(R.id.tv_archive);
        tvVPL = view.findViewById(R.id.tv_firmware);
        tvRPKG = view.findViewById(R.id.tv_rpkg);
        tvROM = view.findViewById(R.id.tv_rom);
        tvRPKGNote = view.findViewById(R.id.tv_additional_note);

        ArrayList<String> devices = new ArrayList<>(Arrays.asList(Emulator.getDevices()));
        deviceAdapter = new ArrayAdapter<>(requireActivity(), android.R.layout.simple_list_item_1, devices);
        Spinner spDevice = view.findViewById(R.id.sp_device_list);
        spDevice.setAdapter(deviceAdapter);
        if (!devices.isEmpty()) {
            int cur = Math.max(0, Math.min(Emulator.getCurrentDevice(), devices.size() - 1));
            spDevice.setSelection(cur, false);
        }
        spDevice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                Emulator.setCurrentDevice(position, false);
                getParentFragmentManager().setFragmentResult(KEY_RESTART, new Bundle());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        Button renameButton = view.findViewById(R.id.bt_rename_device);
        renameButton.setOnClickListener(v -> {
            if (deviceAdapter.isEmpty()) {
                Toast.makeText(getContext(), R.string.no_devices_found, Toast.LENGTH_SHORT).show();
                return;
            }
            AlertDialog.Builder inputNameBuilder = new AlertDialog.Builder(getContext());
            inputNameBuilder.setTitle(getString(R.string.enter_new_name));

            final EditText inputNameField = new EditText(getContext());
            inputNameField.setInputType(InputType.TYPE_CLASS_TEXT);

            LinearLayout containLayout = new LinearLayout(getContext());
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

            params.setMargins(20, 0, 20, 0);
            containLayout.addView(inputNameField, params);
            inputNameBuilder.setView(containLayout);

            inputNameBuilder.setPositiveButton(getString(android.R.string.ok), (dialogInterface, i) -> {
                Emulator.setDeviceName(Emulator.getCurrentDevice(), inputNameField.getText().toString());
                updateDeviceList();
            });
            inputNameBuilder.setNegativeButton(getString(android.R.string.cancel),
                    (dialogInterface, i) -> dialogInterface.cancel());

            inputNameBuilder.show();
        });

        Button deleteButton = view.findViewById(R.id.bt_delete_device);
        deleteButton.setOnClickListener(v -> {
            if (deviceAdapter.isEmpty()) {
                Toast.makeText(getContext(), R.string.no_devices_found, Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(getContext())
                    .setTitle(R.string.delete_device_title)
                    .setMessage(R.string.delete_device_message)
                    .setPositiveButton(R.string.action_context_delete, (dialogInterface, i) -> {
                        if (Emulator.deleteDevice(Emulator.getCurrentDevice())) {
                            AppUtils.restart(requireContext());
                        }
                    })
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
        });

        Button rescanButton = view.findViewById(R.id.bt_rescan_devices);
        rescanButton.setOnClickListener(v -> {
            Emulator.rescanDevices();

            updateDeviceList();
            if (!deviceAdapter.isEmpty()) {
                int cur = Math.max(0, Math.min(Emulator.getCurrentDevice(), deviceAdapter.getCount() - 1));
                spDevice.setSelection(cur, false);
            }
            getParentFragmentManager().setFragmentResult(KEY_RESTART, new Bundle());
            Toast.makeText(getContext(), R.string.completed, Toast.LENGTH_SHORT).show();
        });

        ExpandableLayout recommendedDevicesLayout = view.findViewById(R.id.ex_recommended_device);
        recommendedDevicesLayout.parentLayout.setOnClickListener(v -> {
            if (recommendedDevicesLayout.isExpanded()) {
                recommendedDevicesLayout.collapse();
            } else {
                recommendedDevicesLayout.expand();
            }
        });
        TextView tvWikiInfo = view.findViewById(R.id.tv_wiki_info);
        tvWikiInfo.setMovementMethod(LinkMovementMethod.getInstance());
        String message = String.valueOf(getText(R.string.wiki_info)) +
                getText(R.string.wiki_link);
        tvWikiInfo.setText(Html.fromHtml(message));

        Spinner spInstallMethod = view.findViewById(R.id.sp_device_install_method);
        spInstallMethod.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    mode = INSTALL_MODE.ARCHIVE;
                    llArchive.setVisibility(View.VISIBLE);
                    tvRPKGNote.setVisibility(View.GONE);
                    llRom.setVisibility(View.GONE);
                    llRpkg.setVisibility(View.GONE);
                    llFirmware.setVisibility(View.GONE);
                } else if (position == 1) {
                    mode = INSTALL_MODE.DEVICE_DUMP;
                    llArchive.setVisibility(View.GONE);
                    tvRPKGNote.setVisibility(View.VISIBLE);
                    llRom.setVisibility(View.VISIBLE);
                    llRpkg.setVisibility(needRpkg ? View.VISIBLE : View.GONE);
                    llFirmware.setVisibility(View.GONE);
                } else {
                    mode = INSTALL_MODE.FIRMWARE;
                    llArchive.setVisibility(View.GONE);
                    tvRPKGNote.setVisibility(View.GONE);
                    llFirmware.setVisibility(View.VISIBLE);
                    llRpkg.setVisibility(View.GONE);
                    llRom.setVisibility(View.GONE);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        Button btArchive = view.findViewById(R.id.bt_archive);
        btArchive.setOnClickListener(v -> openArchiveLauncher.launch(new String[]{".zip", ".7z", ".rar", ".ZIP", ".7Z", ".RAR"}));
        Button btRPKG = view.findViewById(R.id.bt_rpkg);
        btRPKG.setOnClickListener(v -> openRpkgLauncher.launch(new String[]{".RPKG", ".rpkg"}));
        Button btROM = view.findViewById(R.id.bt_rom);
        btROM.setOnClickListener(v -> openRomLauncher.launch(new String[]{".ROM", ".rom"}));
        Button btFirmware = view.findViewById(R.id.bt_firmware);
        if (FileUtils.isExternalStorageLegacy()) {
            btFirmware.setOnClickListener(v -> openVplLauncher.launch(new String[]{".VPL", ".vpl"}));
        } else {
            btFirmware.setOnClickListener(v -> openVplFolderLauncher.launch(null));
        }
        cbIsolateDrives = view.findViewById(R.id.cb_isolate_drives);
        Button btInstall = view.findViewById(R.id.bt_device_install);
        btInstall.setOnClickListener(v -> installDevice());
    }

    @Override
    public void onDestroyView() {
        disposables.clear();
        super.onDestroyView();
    }

    private void onArchiveResult(String path) {
        if (path == null) {
            return;
        }
        selectedArchivePath = path;
        tvArchive.setText(NGageFileStaging.getDisplayName(requireContext(), path));
        archiveSet = true;
    }

    private void onVPLResult(String path) {
        if (path == null) {
            return;
        }
        selectedVplPath = path;
        selectedVplFolderPath = null;
        selectedVplFileName = null;
        tvVPL.setText(NGageFileStaging.getDisplayName(requireContext(), path));
        firmwareSet = true;
    }

    private void onVPLFolderResult(String path) {
        if (path == null) {
            return;
        }
        Uri uri = Uri.parse(path);
        DocumentFile root = DocumentFile.fromTreeUri(requireContext(), uri);
        if (root == null) {
            Toast.makeText(getContext(), R.string.ngage_vpl_not_found, Toast.LENGTH_LONG).show();
            return;
        }
        DocumentFile[] dfList = root.listFiles();
        ArrayList<String> names = new ArrayList<>();
        for (DocumentFile df : dfList) {
            String name = df.getName();
            if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".vpl")) {
                names.add(name);
            }
        }

        if (names.isEmpty()) {
            Toast.makeText(getContext(), R.string.ngage_vpl_not_found, Toast.LENGTH_LONG).show();
            return;
        }

        if (names.size() == 1) {
            selectedVplFolderPath = path;
            selectedVplFileName = names.get(0);
            selectedVplPath = null;
            tvVPL.setText(selectedVplFileName);
            firmwareSet = true;
            return;
        }

        new AlertDialog.Builder(requireContext())
                .setItems(names.toArray(new String[0]), (dialogInterface, i) -> {
                    selectedVplFolderPath = path;
                    selectedVplFileName = names.get(i);
                    selectedVplPath = null;
                    tvVPL.setText(selectedVplFileName);
                    firmwareSet = true;
                })
                .show();
    }

    private void onRpkgResult(String path) {
        if (path == null) {
            return;
        }
        selectedRpkgPath = path;
        tvRPKG.setText(NGageFileStaging.getDisplayName(requireContext(), path));
        rpkgSet = true;
    }

    private void onRomResult(String path) {
        if (path == null) {
            return;
        }
        selectedRomPath = path;
        tvROM.setText(NGageFileStaging.getDisplayName(requireContext(), path));
        romSet = true;

        final Context appCtx = requireContext().getApplicationContext();
        disposables.add(Single.fromCallable(() -> {
            try {
                File stagedRom = NGageFileStaging.stageFile(appCtx, path, "rom_probe", "SYM.ROM");
                Emulator.ensureNativeStarted();
                return Emulator.doesRomNeedRPKG(stagedRom.getAbsolutePath());
            } finally {
                NGageFileStaging.cleanupStage(appCtx, "rom_probe");
            }
        }).subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeWith(new DisposableSingleObserver<Boolean>() {
                    @Override
                    public void onSuccess(@NonNull Boolean requiresRpkg) {
                        needRpkg = requiresRpkg;
                        if (llRpkg != null && mode == INSTALL_MODE.DEVICE_DUMP) {
                            llRpkg.setVisibility(needRpkg ? View.VISIBLE : View.GONE);
                        }
                    }

                    @Override
                    public void onError(@NonNull Throwable e) {
                        needRpkg = false;
                        if (llRpkg != null) {
                            llRpkg.setVisibility(View.GONE);
                        }
                    }
                }));
    }

    private void updateDeviceList() {
        deviceAdapter.clear();
        deviceAdapter.addAll(Emulator.getDevices());
        deviceAdapter.notifyDataSetChanged();
    }

    @SuppressLint("CheckResult")
    private void installDevice() {
        if (mode == INSTALL_MODE.ARCHIVE && (!archiveSet || selectedArchivePath == null)) {
            Toast.makeText(getContext(), R.string.ngage_select_file_first, Toast.LENGTH_SHORT).show();
            return;
        } else if (mode == INSTALL_MODE.DEVICE_DUMP) {
            if (!romSet || selectedRomPath == null) {
                Toast.makeText(getContext(), R.string.ngage_select_file_first, Toast.LENGTH_SHORT).show();
                return;
            }
            if (needRpkg && (!rpkgSet || selectedRpkgPath == null)) {
                Toast.makeText(getContext(), R.string.ngage_install_rpkg_missing, Toast.LENGTH_LONG).show();
                return;
            }
        } else if (mode == INSTALL_MODE.FIRMWARE && !firmwareSet) {
            Toast.makeText(getContext(), R.string.ngage_select_file_first, Toast.LENGTH_SHORT).show();
            return;
        }

        ProgressDialog dialog = new ProgressDialog(getActivity());
        dialog.setIndeterminate(true);
        dialog.setProgressStyle(ProgressDialog.STYLE_SPINNER);
        dialog.setCancelable(false);
        dialog.setMessage(getText(R.string.processing));
        dialog.show();

        final Context appCtx = requireContext().getApplicationContext();
        final boolean isolateDrives = cbIsolateDrives.isChecked();
        final INSTALL_MODE activeMode = mode;

        Completable completable = Completable.create(emitter -> {
            final String stageId = "dev_install";
            try {
                NGageFileStaging.cleanupStage(appCtx, stageId);
                Emulator.ensureNativeStarted();
                int result;
                if (activeMode == INSTALL_MODE.ARCHIVE) {
                    File stagedArchive = NGageFileStaging.stageFile(appCtx, selectedArchivePath, stageId, "device.zip");
                    result = Emulator.installDeviceArchive(stagedArchive.getAbsolutePath(), isolateDrives);
                } else if (activeMode == INSTALL_MODE.DEVICE_DUMP) {
                    File stagedRom = NGageFileStaging.stageFile(appCtx, selectedRomPath, stageId, "SYM.ROM");
                    String stagedRpkgPath = "";
                    if (needRpkg && selectedRpkgPath != null) {
                        File stagedRpkg = NGageFileStaging.stageFile(appCtx, selectedRpkgPath, stageId, "device.RPKG");
                        stagedRpkgPath = stagedRpkg.getAbsolutePath();
                    }
                    result = Emulator.installDevice(stagedRpkgPath, stagedRom.getAbsolutePath(), true, isolateDrives);
                } else {
                    String vplPosixPath;
                    if (selectedVplFolderPath != null && selectedVplFileName != null) {
                        File stagedFolder = NGageFileStaging.stageFolder(appCtx, selectedVplFolderPath, stageId);
                        File vplFile = new File(stagedFolder, selectedVplFileName);
                        vplPosixPath = vplFile.getAbsolutePath();
                    } else if (selectedVplPath != null) {
                        File stagedVpl = NGageFileStaging.stageFile(appCtx, selectedVplPath, stageId, "firmware.vpl");
                        vplPosixPath = stagedVpl.getAbsolutePath();
                    } else {
                        throw new IOException(Integer.toString(Emulator.INSTALL_DEVICE_ERROR_VPL_FILE_INVALID));
                    }
                    result = Emulator.installDevice("", vplPosixPath, false, isolateDrives);
                }

                if (result == Emulator.INSTALL_DEVICE_ERROR_NONE) {
                    emitter.onComplete();
                } else {
                    emitter.onError(new IOException(Integer.toString(result)));
                }
            } catch (Exception ex) {
                emitter.onError(ex);
            } finally {
                NGageFileStaging.cleanupStage(appCtx, stageId);
            }
        });

        disposables.add(completable.subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribeWith(new DisposableCompletableObserver() {
                    @Override
                    public void onComplete() {
                        dialog.cancel();
                        updateDeviceList();
                        Toast.makeText(getContext(), R.string.ngage_device_installed_restarting, Toast.LENGTH_SHORT).show();
                        AppUtils.restart(requireContext());
                    }

                    @Override
                    public void onError(@NonNull Throwable e) {
                        dialog.cancel();
                        CharSequence errorToDisplay = NGageFileStaging.mapDeviceInstallError(requireContext(), e);
                        new AlertDialog.Builder(requireActivity())
                                .setTitle(R.string.error)
                                .setMessage(errorToDisplay)
                                .setPositiveButton(android.R.string.ok, null)
                                .show();
                    }
                }));
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            getParentFragmentManager().popBackStackImmediate();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
