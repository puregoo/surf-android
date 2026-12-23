package org.surfandroid.app;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import java.util.Locale;
public final class ResourceProfiler {
 private long lastWall=SystemClock.elapsedRealtime(),lastCpu=Process.getElapsedCpuTime();
 public String sample(){
 long wall=SystemClock.elapsedRealtime(),cpu=Process.getElapsedCpuTime();
 double percent=wall>lastWall?100.0*(cpu-lastCpu)/(wall-lastWall):0;
 lastWall=wall;lastCpu=cpu;
 Debug.MemoryInfo mem=new Debug.MemoryInfo();Debug.getMemoryInfo(mem);
 Runtime rt=Runtime.getRuntime();
 return String.format(Locale.US,"App process PSS: %.1f MiB\nJava heap used: %.1f MiB\nNative heap allocated: %.1f MiB\nCPU (one core): %.1f%%\nRenderer process excluded",mem.getTotalPss()/1024.0,(rt.totalMemory()-rt.freeMemory())/1048576.0,Debug.getNativeHeapAllocatedSize()/1048576.0,percent);
 }
}
