// SPDX-License-Identifier: MIT
package dev.remoteaccess.app.advanced;

import android.content.Context;
import android.os.UserManager;
import androidx.annotation.NonNull;
import androidx.work.BackoffPolicy;
import androidx.work.Constraints;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import java.util.concurrent.TimeUnit;

/** Bounded post-unlock worker that re-arms TCP ADB on Wi-Fi when opted in by the owner. */
public final class TcpAdbAutoArmWorker extends Worker {
  public static final String WORK_NAME = "tcp_adb_auto_arm";
  private static final int MAX_RETRIES = 3;

  public TcpAdbAutoArmWorker(@NonNull Context context, @NonNull WorkerParameters params) {
    super(context, params);
  }

  public static void enqueue(Context context) {
    Constraints constraints =
        new Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build();
    OneTimeWorkRequest request =
        new OneTimeWorkRequest.Builder(TcpAdbAutoArmWorker.class)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build();
    WorkManager.getInstance(context.getApplicationContext())
        .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request);
  }

  public static void cancel(Context context) {
    try {
      WorkManager.getInstance(context.getApplicationContext()).cancelUniqueWork(WORK_NAME);
    } catch (IllegalStateException ignored) {
      // WorkManager may not be initialized in isolated unit tests.
    }
  }

  @NonNull
  @Override
  public Result doWork() {
    Context app = getApplicationContext();
    UserManager um = app.getSystemService(UserManager.class);
    if (um == null || !um.isUserUnlocked()) return Result.success();
    if (!TcpAdbArmer.autoArmEnabled(app) || !AdvancedControl.paired(app)) return Result.success();
    int port = TcpAdbArmer.port(app);
    TcpAdbResult result = TcpAdbArmer.armBlocking(app, port);
    if (!result.ok
        && (TcpAdbResult.REASON_FAILED.equals(result.reason)
            || TcpAdbResult.REASON_BUSY.equals(result.reason)
            || TcpAdbResult.REASON_WIFI_REQUIRED.equals(result.reason))
        && getRunAttemptCount() < MAX_RETRIES) {
      return Result.retry();
    }
    return Result.success();
  }
}
