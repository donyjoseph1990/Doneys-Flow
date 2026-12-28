package com.doneysflow.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

public class AutoBackupJobService extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread(new Runnable() {
            @Override public void run() {
                boolean done = AutoBackupManager.flushPendingSync(
                        getApplicationContext());
                jobFinished(params, !done);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
