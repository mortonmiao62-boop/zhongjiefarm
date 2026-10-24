package com.zhongjie.farm.agent;

import com.zhongjie.farm.common.BizException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.zhongjie.farm.agent.TomatoAgentService.map;

/** Isolated H2, explicit model observations and temporary private JPEG files. No business database. */
class InspectionReviewTest {
    @Test void farmerCanReviewTheirSavedChecklistWithoutRequestingService() throws Exception {
        f.agent.saveCare(source.id, 7L, f.confirmation());
        model();
        AgentRun run = done(request());
        assertEquals("review_ready", run.status, run.error);
        verifyNoInteractions(f.orders, f.orderMapper);
    }
    @Test void unusableRetakesCannotReachJointImageAnalysis() throws Exception {
        model();when(f.model.vision(anyString(),anyString())).thenReturn("{\"status\":\"blurred\",\"observation\":\"无法看清叶片\",\"retake\":[\"对焦后补拍\"]}");
        TomatoAgentService.Request request=request();request.photos.add(photo());AgentRun run=done(request);
        assertEquals("review_ready",run.status,run.error);assertFalse(run.photosComparable);assertEquals("blurred",run.feedback.photos.get(0).quality.status);
        verify(f.model,never()).visionImages(anyList(),anyString());assertTrue(run.evidence.stream().noneMatch(e->"PHOTO".equals(e.id)));
    }
    @Test void mixedRetakesOnlyForwardTheUsablePhoto() throws Exception {
        model();when(f.model.vision(anyString(),anyString())).thenReturn("{\"status\":\"dark\",\"observation\":\"过暗\",\"retake\":[\"补光后拍摄\"]}","{\"status\":\"usable\",\"observation\":\"可看清局部\",\"retake\":[]}");
        TomatoAgentService.Request request=request();request.photos.add(photo());request.photos.add(photo());AgentRun run=done(request);
        assertEquals("review_ready",run.status,run.error);assertEquals("dark",run.feedback.photos.get(0).quality.status);assertEquals("usable",run.feedback.photos.get(1).quality.status);
        verify(f.model).visionImages(argThat(images->images.size()==1),anyString());assertFalse(run.photosComparable);
    }
    @Test void repeatedReviewUsesTheLatestAdviceInsteadOfOriginalChecklist() throws Exception {
        model();AgentRun previous=done(request());
        TomatoAgentService.Request request=request();request.previousRunId=previous.id;
        AgentRun.InspectionFeedback feedback=InspectionReview.validate(previous,request.observation,Collections.emptyList());
        assertEquals(previous.review.nextActions.get(0),feedback.checks.get(0).action);
    }
    @Test void uncheckedStepsCannotBePresentedAsVerifiedAdviceAndOriginalTextIsCanonical() throws Exception {
        AgentRun run=new AgentRun();run.mode="review";run.feedback=InspectionReview.validate(source,request().observation,Collections.emptyList());run.feedback.checks.get(0).result="未检查";run.feedback.checks.get(0).note="";
        for(String id:Arrays.asList("OBSERVATION","HISTORY")){AgentRun.Evidence e=new AgentRun.Evidence();e.id=id;run.evidence.add(e);}
        com.fasterxml.jackson.databind.node.ObjectNode args=(com.fasterxml.jackson.databind.node.ObjectNode)f.json.readTree(assessment("uncertain"));
        args.set("actionReviews",f.json.valueToTree(Collections.singletonList(map("index",0,"decision","keep","nextAction","继续查看根区","reason","尚需核实","evidenceIds",Collections.singletonList("OBSERVATION")))));
        assertThrows(BizException.class,()->InspectionReview.assess(run,args));assertNull(run.review);
        ((com.fasterxml.jackson.databind.node.ObjectNode)args.path("actionReviews").get(0)).put("decision","verify");
        InspectionReview.assess(run,args);assertEquals(source.plan.actions.get(0),run.review.actionReviews.get(0).previousAction);assertEquals("未检查",run.review.actionReviews.get(0).observation);
    }
    @TempDir Path directory;
    TomatoAgentServiceTest f;InspectionPhotoStore photos;AgentRun source;
    @BeforeEach void setup() throws Exception {
        f=new TomatoAgentServiceTest();f.setup();photos=new InspectionPhotoStore();f.set(photos,"directory",directory.toString());f.set(f.agent,"photoStore",photos);
        source=f.draft();source.question="番茄下部叶片发黄";source.plan.hypotheses.add("根区积水相关黄化");source.plan.actions.add("观察根区是否积水");f.store.save(source);
    }
    @AfterEach void cleanup(){f.cleanup();}
    AgentRun.PhotoInput photo() throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(32,32,BufferedImage.TYPE_INT_RGB),"jpg",bytes);
        AgentRun.PhotoInput p=new AgentRun.PhotoInput();p.base64="data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(bytes.toByteArray());p.angle="叶背";p.capturedAt=System.currentTimeMillis();return p;
    }
    TomatoAgentService.Request request() {
        TomatoAgentService.Request r=f.request();r.mode="review";r.previousRunId=source.id;r.submissionId=UUID.randomUUID().toString();r.question="请复核本次现场观察";
        r.observation=new AgentRun.ObservationInput();r.observation.observedAt=System.currentTimeMillis();r.observation.symptomPart="下部老叶";r.observation.rootZone="有积水";r.observation.pestSigns="未检查";r.observation.trend="首次记录";r.observation.notes="用户现场发现根区可见积水";
        AgentRun.CheckInput c=new AgentRun.CheckInput();c.index=0;c.result="已观察";c.note="可见积水，未测量土壤含水量";r.observation.checks.add(c);return r;
    }
    String assessment(String status) throws Exception {
        return f.json.writeValueAsString(map("facts",Collections.singletonList("用户报告根区有积水，尚未现场复验"),"hypotheses",Collections.singletonList(map("index",0,"status",status,"reason","新增自报线索，仍不足以确诊","evidenceIds",Collections.singletonList("OBSERVATION"))),"missingInfo",Collections.singletonList("根区水分未测量"),"nextActions",Collections.singletonList("继续记录根区情况和叶片变化"),"escalation",Collections.singletonList("若持续加重，请当地农技人员核实"),"evidenceIds",Arrays.asList("OBSERVATION","HISTORY")));
    }
    void model() throws Exception {
        when(f.model.vision(anyString(),anyString())).thenReturn("{\"status\":\"usable\",\"observation\":\"局部清楚，不能确诊\",\"retake\":[]}");
        when(f.model.visionImages(anyList(),anyString())).thenReturn("测试图片只提供可见线索，不足以确诊");
        when(f.model.chat(anyList(),anyList())).thenReturn(f.json.readTree(f.tool("draft_review_assessment",assessment("uncertain"))),f.json.readTree(f.response("用户报告积水[OBSERVATION]，原假设仍不确定。")));
    }
    AgentRun done(TomatoAgentService.Request r) throws Exception {return f.await(f.agent.start(7L,r).id);}
    @Test void persistsObservationAndCanonicalCheckWithoutChangingOriginalOrOrder() throws Exception {
        model();AgentRun run=done(request());assertEquals("review_ready",run.status,run.error);assertEquals("观察根区是否积水",run.feedback.checks.get(0).action);
        assertEquals("uncertain",run.review.hypotheses.get(0).status);assertEquals(source.plan.hypotheses.get(0),run.review.hypotheses.get(0).hypothesis);
        assertEquals("awaiting_confirmation",f.store.get(source.id,7L).status);verifyNoInteractions(f.orders,f.orderMapper);
    }
    @Test void savesRealJpegPrivatelyAndNeverPersistsBase64() throws Exception {
        model();TomatoAgentService.Request r=request();r.photos.add(photo());AgentRun run=done(r);
        assertEquals("review_ready",run.status,run.error);String id=run.feedback.photos.get(0).id;assertTrue(Files.exists(directory.resolve(id+".jpg")));
        assertTrue(f.agent.photo(run.id,id,7L).length>0);assertFalse(f.json.writeValueAsString(f.store.get(run.id,7L)).contains("data:image"));
        verify(f.model).visionImages(anyList(),contains("本轮照片"));
    }
    @Test void unauthorizedPhotosAndUnboundPhotoIdsAreRejected() throws Exception {
        model();TomatoAgentService.Request r=request();r.photos.add(photo());AgentRun run=done(r);String id=run.feedback.photos.get(0).id;
        assertThrows(BizException.class,()->f.agent.photo(run.id,id,8L));assertThrows(BizException.class,()->f.agent.photo(source.id,id,7L));assertThrows(BizException.class,()->photos.read("../escape"));
    }
    @Test void duplicateSubmissionReturnsSameRecordButChangedPayloadIsRejected() throws Exception {
        model();TomatoAgentService.Request r=request();AgentRun first=done(r);AgentRun second=f.agent.start(7L,r);assertEquals(first.id,second.id);
        r.observation.notes="内容发生变化";assertThrows(BizException.class,()->f.agent.start(7L,r));verify(f.model,times(2)).chat(anyList(),anyList());
    }
    @Test void invalidSourceOwnerOrCropIsRejectedBeforeSavingPhotos() throws Exception {
        TomatoAgentService.Request r=request();r.photos.add(photo());assertThrows(BizException.class,()->f.agent.start(8L,r));
        f.plots.fetchById(1L).setCropId(99L);assertThrows(BizException.class,()->f.agent.start(7L,r));try(java.util.stream.Stream<Path> paths=Files.list(directory)){assertEquals(0,paths.count());}verifyNoInteractions(f.model);
    }
    @Test void uncheckedItemsAreNotAssumedNormalAndEmptySubmissionIsRejected() {
        TomatoAgentService.Request r=request();r.observation.symptomPart="未检查";r.observation.rootZone="未检查";r.observation.notes="";r.observation.checks.get(0).result="未检查";
        assertThrows(BizException.class,()->f.agent.start(7L,r));verifyNoInteractions(f.model);
    }
    @Test void validatesObservationTimeCheckIndicesAndRealImageDimensions() throws Exception {
        TomatoAgentService.Request r=request();r.observation.observedAt=System.currentTimeMillis()+3600000;assertThrows(BizException.class,()->f.agent.start(7L,r));
        r.observation.observedAt=System.currentTimeMillis();r.observation.checks.get(0).index=99;assertThrows(BizException.class,()->f.agent.start(7L,r));
        AgentRun.PhotoInput p=photo();p.base64="data:image/jpeg;base64,/9j/AA==";assertThrows(BizException.class,()->InspectionPhotoStore.validate(p));
    }
    @Test void fourPhotosAreRejectedBeforeModel() throws Exception {
        TomatoAgentService.Request r=request();for(int i=0;i<4;i++)r.photos.add(photo());assertThrows(BizException.class,()->f.agent.start(7L,r));verifyNoInteractions(f.model);
    }
    @Test void failedModelRetainsPhotosAndCanRetryWithoutTouchingOriginalRecord() throws Exception {
        when(f.model.chat(anyList(),anyList())).thenReturn(null);TomatoAgentService.Request r=request();r.photos.add(photo());AgentRun failed=done(r);
        assertEquals("failed",failed.status);assertNotNull(failed.feedback);assertTrue(f.agent.photo(failed.id,failed.feedback.photos.get(0).id,7L).length>0);
        Thread.sleep(30);model();AgentRun retry=f.await(f.agent.retryReview(failed.id,7L).id);assertEquals("review_ready",retry.status,retry.error);assertNotEquals(failed.id,retry.id);assertEquals("failed",f.store.get(failed.id,7L).status);
    }
    @Test void nextReviewReceivesPreviousAndNewPhotosWithSeparateLabels() throws Exception {
        model();TomatoAgentService.Request r=request();r.photos.add(photo());AgentRun first=done(r);Thread.sleep(30);model();clearInvocations(f.model);
        r=request();r.previousRunId=first.id;r.photos.add(photo());AgentRun second=done(r);assertEquals("review_ready",second.status,second.error);
        org.mockito.ArgumentCaptor<List> images=org.mockito.ArgumentCaptor.forClass(List.class);verify(f.model).visionImages(images.capture(),contains("历史照片"));assertEquals(2,images.getValue().size());
    }
    @Test void confirmedDiagnosisStatusAndUnknownReferencesCannotBecomeReview() throws Exception {
        AgentRun run=new AgentRun();run.mode="review";run.feedback=new AgentRun.InspectionFeedback();run.feedback.priorHypotheses.add("原假设");AgentRun.Evidence e=new AgentRun.Evidence();e.id="OBSERVATION";run.evidence.add(e);AgentRun.Evidence history=new AgentRun.Evidence();history.id="HISTORY";run.evidence.add(history);
        assertThrows(BizException.class,()->InspectionReview.assess(run,f.json.readTree(assessment("confirmed"))));
        assertThrows(BizException.class,()->InspectionReview.assess(run,f.json.readTree(assessment("uncertain").replace("HISTORY","RAG-0000000000000000"))));
    }
    @Test void timelineIsOwnedAndIncludesReviewInItsOriginalPlot() throws Exception {
        model();AgentRun run=done(request());assertTrue(f.agent.timeline(1L,7L).stream().anyMatch(t->run.id.equals(t.id)));assertThrows(BizException.class,()->f.agent.timeline(1L,8L));
    }
}
