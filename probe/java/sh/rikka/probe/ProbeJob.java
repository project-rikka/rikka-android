package sh.rikka.probe;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Work that is done later. */
public final class ProbeJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters parameters) {
        ErrandsActivity.log("job " + parameters.getJobId() + " runs");
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters parameters) {
        return false;
    }
}
