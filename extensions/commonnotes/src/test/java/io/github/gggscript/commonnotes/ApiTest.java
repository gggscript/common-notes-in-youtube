package io.github.gggscript.commonnotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class ApiTest {
    @Test
    public void readsNotesInTimelineOrder() throws Exception {
        List<Note> notes = Api.parseNotes(new JSONArray("["
                + "{'id':'2','note':'Second','p_helpful':0.9,'claim':{'claim':'c','context_quote':null,"
                + "'updated_quote':null,'start_seconds':20,'end_seconds':null},'sources':[]},"
                + "{'id':'3','note':'Gone','p_helpful':0.9,'claim':{'claim':'c','context_quote':'q',"
                + "'updated_quote':'edited','start_seconds':5,'end_seconds':9},'sources':[]},"
                + "{'id':'1','note':' First ','p_helpful':0.35,'claim':{'claim':'c','context_quote':'two\\nlines',"
                + "'updated_quote':null,'start_seconds':3,'end_seconds':8},'sources':["
                + "{'url':'https://b.com/','sort_order':1},{'url':'https://a.com/','sort_order':0},"
                + "{'url':'https://b.com/','sort_order':2}]},"
                + "{'id':'0','note':'Whole video','p_helpful':0.1,'claim':{'claim':'c','context_quote':'q',"
                + "'updated_quote':null,'start_seconds':null,'end_seconds':null},'sources':null}]"));

        assertEquals(3, notes.size());
        assertFalse(notes.get(0).hasTime());
        assertEquals(Note.Rating.NOT_HELPFUL, notes.get(0).rating);
        assertEquals("First", notes.get(1).text);
        assertEquals("two lines", notes.get(1).quote);
        assertEquals(Arrays.asList("https://a.com/", "https://b.com/"), notes.get(1).sources);
        assertEquals(8_000, notes.get(1).endMs);
        assertEquals("c", notes.get(2).quote);
        assertEquals(50_000, notes.get(2).endMs);
        assertEquals(Note.Rating.HELPFUL, notes.get(2).rating);
    }

    @Test
    public void movesLinksAtTheEndToTheSources() throws Exception {
        List<Note> notes = Api.parseNotes(new JSONArray("["
                + "{'id':'1','note':'See https://x.com/ too. https://a.com/1\\n\\nhttps://b.com/','claim':{},"
                + "'sources':[{'url':'https://b.com/'}]},"
                + "{'id':'2','note':'https://a.com/','claim':{},'sources':[]}]"));
        assertEquals("See https://x.com/ too.", notes.get(0).text);
        assertEquals(Arrays.asList("https://a.com/1", "https://b.com/"), notes.get(0).sources);
        assertEquals("https://a.com/", notes.get(1).text);
    }

    @Test
    public void countsVotes() throws Exception {
        String counts = "'note':'n','claim':{},'helpful_count':3,'somewhat_helpful_count':1,'not_helpful_count':0,";
        List<Note> notes = Api.parseNotes(new JSONArray("["
                + "{'id':'1'," + counts + "'p_helpful':0.8,'author_id':'me','created_at':'2999-01-01T00:00:00+00:00'},"
                + "{'id':'2'," + counts + "'p_helpful':0.5,'created_at':'2999-01-01T00:00:00+00:00'},"
                + "{'id':'3'," + counts + "'p_helpful':0.5,'created_at':'2026-01-01T00:00:00.123456+00:00'},"
                + "{'id':'4'," + counts + "'p_helpful':0.5}]"));
        assertEquals(2, notes.get(0).votes(Note.HELPFUL));
        assertTrue(notes.get(0).showsVotes());
        assertFalse(notes.get(1).showsVotes());
        assertTrue(notes.get(2).showsVotes());
        assertFalse(notes.get(3).showsVotes());

        Note note = notes.get(1);
        note.vote = note.countedVote = Note.HELPFUL;
        assertTrue(note.showsVotes());
        assertEquals(3, note.votes(Note.HELPFUL));
        note.vote = Note.NOT_HELPFUL;
        assertEquals(2, note.votes(Note.HELPFUL));
        assertEquals(1, note.votes(Note.SOMEWHAT));
        assertEquals(1, note.votes(Note.NOT_HELPFUL));
    }

    @Test
    public void survivesBrokenNotes() throws Exception {
        String endless = String.join("", java.util.Collections.nCopies(100_000, "long "));
        List<Note> notes = Api.parseNotes(new JSONArray("[{'id':'1','note':'" + endless + "','p_helpful':'?',"
                + "'claim':{'start_seconds':'soon'},'sources':[null,{},{'url':'intent://evil'},"
                + "{'url':'https://a.com/'}]}]"));
        assertEquals(3_000, notes.get(0).text.length(), 5);
        assertEquals("", notes.get(0).quote);
        assertFalse(notes.get(0).hasTime());
        assertEquals(Arrays.asList("https://a.com/"), notes.get(0).sources);
        assertThrows(org.json.JSONException.class, () -> Api.parseNotes(new JSONArray("[{'renamed':1}]")));
    }

    @Test
    public void findsTheVideoInEveryFormOfItsAddress() {
        for (String url : new String[]{
                "https://www.youtube.com/watch?v=uMhz1C2Qzm8",
                "https://m.youtube.com/watch?app=desktop&v=uMhz1C2Qzm8&t=5s",
                "https://youtu.be/uMhz1C2Qzm8?si=x",
                "https://www.youtube.com/shorts/uMhz1C2Qzm8",
                "https://www.youtube.com/live/uMhz1C2Qzm8",
        }) assertEquals(url, "uMhz1C2Qzm8", VideoIds.fromUrl(url));
        assertNull(VideoIds.fromUrl("https://example.com/watch?v=uMhz1C2Qzm8"));
        assertNull(VideoIds.fromUrl("https://www.youtube.com/@name"));
    }

    @Test
    public void tellsWhetherAVideoWasChecked() throws Exception {
        assertEquals(Progress.Kind.UNCHECKED, Progress.ofItem(null).kind);
        assertEquals(Progress.Kind.UNCHECKED, progressOf("{'status':'done','checked_scope':'selection'}"));
        assertEquals(Progress.Kind.DONE,
                progressOf("{'status':'done','checked_scope':'page','first_checked_at':'2026-01-01'}"));
        assertEquals(Progress.Kind.UNREADABLE, progressOf("{'status':'done','skip_reason':'no captions'}"));
    }

    private static Progress.Kind progressOf(String row) throws Exception {
        return Progress.ofItem(new Api.Item(new JSONObject(row))).kind;
    }

    @Test
    public void followsARequest() throws Exception {
        Api.RequestStatus linked = new Api.RequestStatus(new JSONObject("{'status':'done','item_id':'1'}"));
        assertEquals("Waiting in line", Progress.ofRequest(null, null, 0, 0).line);
        assertEquals("2 of 5 claims checked", Progress.ofRequest(linked, new Api.Item(new JSONObject(
                "{'status':'processing','progress':{'stage':'checking','total':5}}")), 4, 2).line);
        assertEquals(Progress.Kind.DONE, Progress.ofRequest(linked, new Api.Item(new JSONObject(
                "{'status':'done','checked_scope':'page','first_checked_at':'2026-01-01'}")), 0, 0).kind);
        assertEquals(Progress.Kind.FAILED, Progress.ofRequest(
                new Api.RequestStatus(new JSONObject("{'status':'error','item_id':null}")), null, 0, 0).kind);
    }

    @Test
    public void formatsTimes() {
        assertEquals("0:05", NoteView.formatTime(5_000));
        assertEquals("1:02:03", NoteView.formatTime(3_723_000));
    }
}
