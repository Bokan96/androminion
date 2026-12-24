package com.mehtank.androminion.fragments;

import android.content.pm.PackageManager.NameNotFoundException;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.fragment.app.Fragment;

import com.mehtank.androminion.R;
import com.mehtank.androminion.util.Updates;

public class AboutFragment extends Fragment {
	private static final String TAG = "AboutFragment";

	@Override
	public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
		ScrollView scrollView = (ScrollView) inflater.inflate(R.layout.fragment_about, container, false);

		// inflate doesn't care about replacing the version String, let's do this now:
		String version = "";
		try {
			version = getString(R.string.version, getActivity().getPackageManager().getPackageInfo(getActivity().getPackageName(), 0).versionName);
		} catch (NameNotFoundException e) {
			Log.e(TAG, "Version string not found. Setting dummy version.");
			version = "0.0";
		}
		;
		TextView tv = (TextView) scrollView.findViewById(R.id.version);
		tv.setText(version);

		final Button check = (Button) scrollView.findViewById(R.id.checkUpdate);
		check.setVisibility(Updates.available() ? View.VISIBLE : View.GONE);
		check.setOnClickListener(v -> {
			check.setEnabled(false);
			check.setText(R.string.update_checking);
			Updates.check(getActivity(), (newer, error) -> {
				if (!isAdded())
					return;
				check.setEnabled(true);
				check.setText(R.string.update_check);
				if (error != null)
					Toast.makeText(getActivity(), getString(R.string.update_failed, error), Toast.LENGTH_LONG).show();
				else if (newer != null)
					Updates.offer(getActivity(), newer);
				else
					Toast.makeText(getActivity(), R.string.update_none, Toast.LENGTH_SHORT).show();
			});
		});

		return scrollView;

	}

	@Override
	public void onResume() {
		super.onResume();
		Updates.resume(requireActivity()); // back from allowing the app to install the update
	}
}