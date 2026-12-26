package com.lostFound.lostFound;

import com.lostFound.lostFound.service.*;
import com.lostFound.lostFound.controller.ApiController;
import com.lostFound.lostFound.dto.ChatDtos.ChatRequest;
import com.lostFound.lostFound.Entity.User;
import com.lostFound.lostFound.Entity.LostItem;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatbotTest {
    final ChatbotService bot=new ChatbotService();
    @Test void questions() {
        assertEquals("FOUND",bot.classify("How do I report a found item?",null).name());
        assertEquals("CLAIM",bot.classify("How do I claim a found phone?",null).name());
        assertEquals("STATUS",bot.classify("What is my claim status?",null).name());
        assertTrue(bot.reply("Mera phone kho gaya").contains("kholein"));
        assertTrue(bot.reply("फोन मिला है").contains("मिलने की जगह"));
        assertTrue(bot.reply("मेरा बैग खो गया").contains("I lost"));
        assertTrue(bot.reply("साइन अप कैसे करें").contains("Create an account"));
        assertTrue(bot.reply("Wall of Honesty").contains("Share your story"));
        assertTrue(bot.reply("How do I sign up?").contains("Create an account"));
        assertTrue(bot.reply("track status").contains("PENDING"));
        assertEquals("FOUND",bot.classify("Aur photo?", "FOUND").name());
        assertTrue(new GeminiChat("", "test").answer("hello",ChatbotService.Topic.HELP).isEmpty());
    }
    @Test void privateStatus() {
        var users=mock(UserService.class);
        var items=mock(ItemService.class);
        var claims=mock(ClaimService.class);
        var ai=mock(GeminiChat.class);
        var api=new ApiController(users,items,claims,bot,ai);
        assertEquals("FOUND",api.chatbot(new ChatRequest("found item",null,null),null).topic());
        var query=new ChatRequest("my status",null,true);
        assertTrue(api.chatbot(query,null).answer().contains("Sign in"));
        verifyNoInteractions(users,items,claims);
        var auth=mock(Authentication.class);
        when(auth.isAuthenticated()).thenReturn(true);
        when(auth.getName()).thenReturn("demo");
        var user=new User();
        when(users.currentOrAnonymous("demo")).thenReturn(user);
        var lost=new LostItem();
        lost.setItemName("Bag");
        lost.setStatus("MATCHED");
        when(items.lostItemsFor(user)).thenReturn(List.of(lost));
        assertTrue(api.chatbot(query,auth).answer().contains("Bag — MATCHED"));
        verify(ai,never()).answer(any(),any());
    }
}
