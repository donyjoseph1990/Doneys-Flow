package com.doneysflow.app;

import android.app.job.*;

public class AutoUpdateJobService extends JobService {
  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(new Runnable() {
      @Override public void run() {
        boolean ok = AutoUpdateHelper.checkBgSync(getApplicationContext());
        jobFinished(p, p.getJobId() == AutoUpdateHelper.JOB_N && !ok);
      }
    }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return true; }
}
