package com.zhongjie.farm.controller.web;

import com.zhongjie.farm.agent.*;
import com.zhongjie.farm.common.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.util.List;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.annotation.PreDestroy;

@RestController
@RequestMapping("/web/ai/runs")
public class TomatoAgentController {
    @Resource private TomatoAgentService agent;
    @Resource private PlantingAdvisor planting;
    @Resource private FarmerActions farmerActions;
    public static class ReminderInput { public Long dueAt; }
    @FarmerOnly @GetMapping("/due-reminders")
    public FarmResponse<List<FarmerActions.Reminder>> dueReminders(HttpSession session) {
        return FarmResponse.ok(farmerActions.due(Auths.requireFarmerId(session)));
    }
    @FarmerOnly @PostMapping("/{id}/actions")
    public FarmResponse<AgentRun> recordAction(@PathVariable String id,@RequestBody FarmerActions.Input input,HttpSession session) {
        return FarmResponse.ok(farmerActions.record(id,Auths.requireFarmerId(session),input));
    }
    @FarmerOnly @PostMapping("/{id}/reminder")
    public FarmResponse<AgentRun> reminder(@PathVariable String id,@RequestBody ReminderInput input,HttpSession session) {
        if(input==null || input.dueAt==null)throw BizException.wrongParam("请选择复查时间");
        return FarmResponse.ok(farmerActions.remind(id,Auths.requireFarmerId(session),input.dueAt));
    }
    private final ScheduledExecutorService events = Executors.newScheduledThreadPool(2, r -> {Thread t=new Thread(r,"agent-events");t.setDaemon(true);return t;});
    private final ConcurrentHashMap<Long,AtomicInteger> subscriptions=new ConcurrentHashMap<>();
    @PreDestroy public void stopEvents(){events.shutdownNow();}
    @FarmerOnly @GetMapping(value="/{id}/events",produces="text/event-stream")
    public SseEmitter events(@PathVariable String id,HttpSession session) {
        Long fid=Auths.requireFarmerId(session); agent.get(id,fid);
        AtomicInteger count=subscriptions.computeIfAbsent(fid,k->new AtomicInteger());
        if(count.incrementAndGet()>2){count.decrementAndGet();throw new BizException(429,"任务连接过多，请关闭其他任务页面");}
        SseEmitter emitter=new SseEmitter(60000L); AtomicBoolean closed=new AtomicBoolean();
        AtomicReference<ScheduledFuture<?>> future=new AtomicReference<>(); final long[] last={-1};
        Runnable cleanup=()->{if(closed.compareAndSet(false,true)){count.decrementAndGet();ScheduledFuture<?> job=future.get();if(job!=null)job.cancel(false);}};
        emitter.onCompletion(cleanup);emitter.onTimeout(()->{cleanup.run();emitter.complete();});emitter.onError(e->cleanup.run());
        future.set(events.scheduleAtFixedRate(()->{
            if(closed.get())return;
            try {
                if(!fid.equals(Auths.requireFarmerId(session)))throw new BizException(401,"登录已变化");
                AgentRun run=agent.get(id,fid);
                if(last[0]!=run.updatedAt){emitter.send(SseEmitter.event().name("snapshot").id(String.valueOf(run.updatedAt)).data(run));last[0]=run.updatedAt;}
                if(!"queued".equals(run.status) && !"running".equals(run.status)){cleanup.run();emitter.complete();}
            } catch(Exception e){cleanup.run();emitter.complete();}
        },100,400,TimeUnit.MILLISECONDS));
        return emitter;
    }
    @FarmerOnly @GetMapping("/plot/{plotId}/timeline")
    public FarmResponse<List<AgentRun>> timeline(@PathVariable Long plotId,HttpSession session){return FarmResponse.ok(agent.timeline(plotId,Auths.requireFarmerId(session)));}
    @FarmerOnly @GetMapping("/{id}/photos/{photoId}")
    public org.springframework.http.ResponseEntity<byte[]> photo(@PathVariable String id,@PathVariable String photoId,HttpSession session){
        byte[] bytes=agent.photo(id,photoId,Auths.requireFarmerId(session));
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore()).contentType(org.springframework.http.MediaType.IMAGE_JPEG).header("X-Content-Type-Options","nosniff").body(bytes);
    }
    @FarmerOnly @PostMapping("/{id}/retry-review")
    public FarmResponse<AgentRun> retryReview(@PathVariable String id,HttpSession session){return FarmResponse.ok(agent.retryReview(id,Auths.requireFarmerId(session)));}
    @FarmerOnly @PostMapping
    public FarmResponse<AgentRun> start(@RequestBody TomatoAgentService.Request request, HttpSession session) {
        return FarmResponse.ok(agent.start(Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @GetMapping
    public FarmResponse<List<AgentRun>> list(HttpSession session) { return FarmResponse.ok(agent.recent(Auths.requireFarmerId(session))); }
    @FarmerOnly @GetMapping("/{id}")
    public FarmResponse<AgentRun> get(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.get(id, Auths.requireFarmerId(session))); }
    @FarmerOnly @DeleteMapping("/{id}")
    public FarmResponse<List<String>> delete(@PathVariable String id,HttpSession session) {
        return FarmResponse.ok(agent.deleteHistory(id,Auths.requireFarmerId(session)));
    }
    @FarmerOnly @PostMapping("/{id}/confirm")
    public FarmResponse<AgentRun> confirm(@PathVariable String id, @RequestBody TomatoAgentService.Confirmation request, HttpSession session) {
        return FarmResponse.ok(agent.confirm(id, Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @PostMapping("/{id}/care")
    public FarmResponse<AgentRun> saveCare(@PathVariable String id, @RequestBody TomatoAgentService.Confirmation request, HttpSession session) {
        return FarmResponse.ok(agent.saveCare(id, Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @PostMapping("/{id}/cancel")
    public FarmResponse<AgentRun> cancel(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.cancel(id, Auths.requireFarmerId(session))); }
    @FarmerOnly @PostMapping("/{id}/planting/confirm")
    public FarmResponse<AgentRun> confirmPlanting(@PathVariable String id, @RequestBody PlantingAdvisor.Confirmation request, HttpSession session) {
        return FarmResponse.ok(planting.confirm(id, Auths.requireFarmerId(session), request));
    }
    @FarmerOnly @PostMapping("/{id}/planting/start")
    public FarmResponse<AgentRun> startPlanting(@PathVariable String id,@RequestBody PlantingAdvisor.StartInput input,HttpSession session) {
        return FarmResponse.ok(planting.start(id,Auths.requireFarmerId(session),input));
    }
    @FarmerOnly @PostMapping("/{id}/order")
    public FarmResponse<AgentRun> order(@PathVariable String id, HttpSession session) { return FarmResponse.ok(agent.refreshOrder(id, Auths.requireFarmerId(session))); }
}
