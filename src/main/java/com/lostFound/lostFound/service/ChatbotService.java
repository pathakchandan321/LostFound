package com.lostFound.lostFound.service;

import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class ChatbotService {
    public enum Topic {
        STATUS("Sign in and open My reports for item and claim updates. MATCHED means a possible match. PENDING means review, HANDOVER_PENDING means collect from the admin, and HANDOVER_COMPLETED means returned.",
               "Sign in karke My reports dekhein. MATCHED matlab possible match, PENDING matlab review, HANDOVER_PENDING mein admin se collect karein aur HANDOVER_COMPLETED matlab item mil gaya."),
        CLAIM("Open My reports → Matched items. Choose your lost report, add proof of ownership and submit the claim. After approval, collect the item from the admin.",
              "My reports mein Matched items kholein. Apni lost report chunein, ownership ka proof likhein aur claim bhejein. Approval ke baad admin se item lein."),
        FOUND("Choose I found an item. Enter the item name, where you found it and a description. A photo is optional. Keep it safe for a verified handover.",
              "I found an item kholein. Item ka naam, milne ki jagah aur pehchan likhein. Photo optional hai. Handover tak item safe rakhein."),
        LOST("Choose I lost an item. Add the name, last known location and description. A photo is optional. Check My reports for matches.",
             "I lost an item kholein. Naam, last location aur pehchan likhein. Photo optional hai. Matches ke liye My reports dekhein."),
        WALL("After claim approval, the finder can open My reports → Claims and return stories → Share your story. Your username, story and optional photo appear publicly after handover and admin review. Ask everyone pictured for permission.",
             "Claim approve hone par finder My reports → Claims and return stories → Share your story kholein. Username, story aur optional photo handover aur admin approval ke baad public honge. Photo mein sabki permission lein."),
        SIGNUP("Choose Create an account. Enter a unique username, an unused email and a password. Then sign in with your username. If already registered, use Sign in.",
               "Create an account par naya username, unused email aur password daalein. Phir username se sign in karein. Account pehle se hai toh Sign in kholein."),
        LOGIN("Open Sign in and enter your registered username and password. Never share your password in chat.",
              "Sign in kholein aur registered username aur password daalein. Chat mein password kabhi na bhejein."),
        MATCH("FindX compares item names and locations. Check My reports for private match alerts. A match still needs ownership verification.",
              "FindX naam aur location compare karta hai. My reports mein match alerts dekhein. Ownership ka proof bhi dena hoga."),
        ADMIN("Admins review claims, approve or reject them and confirm handovers. Check My reports for updates.",
              "Admin claim check karke approve ya reject karte hain aur handover confirm karte hain. My reports mein updates dekhein."),
        HELP("I can help with lost or found reports, claims, status, registration and the Wall of Honesty. What would you like to do?",
             "Main lost ya found report, claim, status, signup aur Wall of Honesty mein madad kar sakta hoon. Kya jaanna hai?");
        public final String en, hi;
        Topic(String en, String hi) { this.en=en; this.hi=hi; }
    }

    private boolean has(String s, String words) {
        return Pattern.compile("(?U)\\b(?:" + words + ")\\b").matcher(s).find();
    }

    public Topic classify(String s, String previous) {
        s = s.toLowerCase(Locale.ROOT).strip().replaceAll("[-_ ]+", " ");
        if (has(s,"status|track|tracking|update|updates|pending|approved|rejected|completed|स्थिति|स्टेटस|kaha hai|kahan hai|kya hua|कहाँ है|क्या हुआ|kitne|my reports|mere reports")) return Topic.STATUS;
        if (has(s,"wall|honesty|story|stories|कहानी|ईमानदारी|kahani|share photo")) return Topic.WALL;
        if (has(s,"signup|sign up|साइन अप|register|registration|create (an )?account|account banana|खाता|अकाउंट|रजिस्टर")) return Topic.SIGNUP;
        if (has(s,"login|log in|sign in|साइन इन|signin|लॉगिन")) return Topic.LOGIN;
        if (has(s,"claim|claims|proof|ownership|क्लेम|दावा|wapas kaise lu")) return Topic.CLAIM;
        if (has(s,"match|matches|matching|alerts?|notification|मैच")) return Topic.MATCH;
        if (has(s,"admin|administrator|एडमिन")) return Topic.ADMIN;
        if (has(s,"lost|missing|kho|khoya|gum|gumm|chori|खो|गुम|खोया|nahi mil raha")) return Topic.LOST;
        if (has(s,"found|mila|mili|miley|mil gaya|मिला|मिली|पाया")) return Topic.FOUND;
        if (previous != null && has(s,"then|next|how|where|photo|image|details|aur|phir|kaise|फिर|कैसे|फोटो")) {
            try { return Topic.valueOf(previous); } catch (IllegalArgumentException ignored) { }
        }
        return Topic.HELP;
    }

    public boolean hindi(String text) {
        return text.matches("(?s).*[ऀ-ॿ].*") || has(text.toLowerCase(Locale.ROOT),
            "mera|meri|mere|mujhe|mughe|kho|gum|mila|mili|hai|h|kaise|kya|kahan|kaha|karu|nahi|karna|batao|phir|aur|chahiye|gaya|kare|karein|karo");
    }

    public String localAnswer(Topic topic, String question) {
        if (question.codePoints().anyMatch(cp -> cp >= 0x900 && cp <= 0x97f)) {
            return switch (topic) {
                case LOST -> "I lost an item खोलें। सामान का नाम, आखिरी जगह और पहचान लिखें। फोटो ज़रूरी नहीं है। मिलान के लिए My reports देखें।";
                case FOUND -> "I found an item खोलें। सामान का नाम, मिलने की जगह और पहचान लिखें। फोटो ज़रूरी नहीं है।";
                case CLAIM -> "My reports में Matched items खोलें। अपनी रिपोर्ट चुनें और पहचान का सबूत देकर दावा भेजें। मंज़ूरी के बाद एडमिन से सामान लें।";
                case STATUS -> "अपनी रिपोर्ट और दावे की स्थिति देखने के लिए साइन इन करके My reports खोलें।";
                case WALL -> "सामान लौटाने के बाद My reports में Share your story चुनें। नाम, कहानी और फोटो सार्वजनिक होंगे। फोटो में दिखने वाले सभी लोगों की अनुमति लें।";
                case SIGNUP -> "Create an account खोलें। नया यूज़रनेम, ईमेल और पासवर्ड दर्ज करें। फिर साइन इन करें।";
                case LOGIN -> "Sign in खोलें। अपना यूज़रनेम और पासवर्ड वहीं दर्ज करें। चैट में पासवर्ड न भेजें।";
                case MATCH -> "नाम और जगह के आधार पर मिलान होता है। My reports में सूचनाएँ देखें।";
                case ADMIN -> "एडमिन दावे की जाँच करके सामान सौंपने की पुष्टि करते हैं।";
                case HELP -> "मैं खोए या मिले सामान की रिपोर्ट, दावे और खाते की जानकारी में मदद कर सकता हूँ। आप क्या जानना चाहते हैं?";
            };
        }
        return hindi(question) ? topic.hi : topic.en;
    }
    public String reply(String message) {
        String s = message == null ? "" : message;
        Topic t = classify(s, null);
        return localAnswer(t, s);
    }
}
