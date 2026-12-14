// app/src/test/java/id/yomi/app/sources/extract/PackedJsTest.kt
package id.yomi.app.sources.extract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackedJsTest {

    // Vektor dibuat dengan pengemas bergaya Dean Edwards dari sumber yang diketahui (lihat hasil di bawah).
    private val radix62 = """eval(function(p,a,c,k,e,d){while(c--)if(k[c])p=p.replace(new RegExp('\\b'+e(c)+'\\b','g'),k[c]);return p}('0 1=2(\'3\');1.4({5:"6://7.8.9/a/b.c",d:\'a\'});',62,14,'var|player|jwplayer|vid|setup|file|https|cdn|example|com|hls|master|m3u8|type'.split('|'),0,{}))"""
    private val radix62Plain = """var player=jwplayer('vid');player.setup({file:"https://cdn.example.com/hls/master.m3u8",type:'hls'});"""

    private val radix10 = """eval(function(p,a,c,k,e,d){while(c--)if(k[c])p=p.replace(new RegExp('\\b'+e(c)+'\\b','g'),k[c]);return p}('0 1=2;0 3=4;0 5=1+3;6.7(5);',10,8,'var|a|1|b|2|c|document|write'.split('|'),0,{}))"""
    private val radix10Plain = "var a=1;var b=2;var c=a+b;document.write(c);"

    private val radix36 = """eval(function(p,a,c,k,e,d){while(c--)if(k[c])p=p.replace(new RegExp('\\b'+e(c)+'\\b','g'),k[c]);return p}('0:[{1:"2://3.4/5.6"}]; 7 8="9\'a";',36,11,'sources|file|https|x|y|v|mp4|var|l|it|s'.split('|'),0,{}))"""
    private val radix36Plain = """sources:[{file:"https://x.y/v.mp4"}]; var l="it's";"""

    @Test fun unpacksRadix62WithEscapedQuotes() {
        assertEquals(radix62Plain, PackedJs.unpack(radix62))
    }

    @Test fun unpacksRadix10WhereWordsAreDigits() {
        assertEquals(radix10Plain, PackedJs.unpack(radix10))
    }

    @Test fun unpacksRadix36WithApostropheInsideString() {
        assertEquals(radix36Plain, PackedJs.unpack(radix36))
    }

    @Test fun detectsOnlyPackedScripts() {
        assertTrue(PackedJs.detect(radix62))
        assertTrue(PackedJs.detect("var x = 1;\n$radix10\nvar y = 2;"))
        assertFalse(PackedJs.detect("var player = jwplayer('x');"))
        assertFalse(PackedJs.detect(""))
    }

    @Test fun unpackReturnsNullForNonPacked() {
        assertNull(PackedJs.unpack("console.log('halo');"))
        assertNull(PackedJs.unpack(""))
    }

    @Test fun unpackWorksWhenPackedScriptIsEmbeddedInHtml() {
        val html = "<html><script type=\"text/javascript\">$radix62</script></html>"
        assertEquals(radix62Plain, PackedJs.unpack(html))
    }

    @Test fun unknownIndexKeepsWordAsIs() {
        // indeks 5 di luar kamus berisi 2 kata: kata dibiarkan
        val s = "eval(function(p,a,c,k,e,d){}('0 1 5',10,2,'foo|bar'.split('|'),0,{}))"
        assertEquals("foo bar 5", PackedJs.unpack(s))
    }

    @Test fun indexExactlyAtDictionarySizeKeepsWord() {
        val s = "eval(function(p,a,c,k,e,d){}('0 2',10,2,'foo|bar'.split('|'),0,{}))"
        assertEquals("foo 2", PackedJs.unpack(s))
    }

    @Test fun emptyDictionaryEntryKeepsWord() {
        val s = "eval(function(p,a,c,k,e,d){}('0 1',10,2,'|bar'.split('|'),0,{}))"
        assertEquals("0 bar", PackedJs.unpack(s))
    }

    @Test fun invalidRadixIsRejected() {
        val s = "eval(function(p,a,c,k,e,d){}('0',99,1,'foo'.split('|'),0,{}))"
        assertNull(PackedJs.unpack(s))
    }

    @Test fun decodeUsesPackerDigitOrder() {
        assertEquals(0, PackedJs.decode("0", 62))
        assertEquals(10, PackedJs.decode("a", 62))
        assertEquals(35, PackedJs.decode("z", 62))
        assertEquals(36, PackedJs.decode("A", 62))
        assertEquals(61, PackedJs.decode("Z", 62))
        assertEquals(62, PackedJs.decode("10", 62))
        assertEquals(36 * 62 + 1, PackedJs.decode("A1", 62))
    }

    @Test fun decodeRejectsDigitsOutOfRadix() {
        assertNull(PackedJs.decode("a", 10))
        assertNull(PackedJs.decode("A", 36))
        assertNull(PackedJs.decode("a-b", 62))
        assertNull(PackedJs.decode("zzzzzzzzzzzz", 62))
    }

    // radix10 dibungkus lagi (radix 62): lapisan luar membuka ke radix10, lapisan dalam ke teks asli.
    private val nested = """eval(function(p,a,c,k,e,d){while(c--)if(k[c])p=p.replace(new RegExp('\\b'+e(c)+'\\b','g'),k[c]);return p}('0(1(2,3,4,5,6,7){8(4--)9(5[4])2=2.a(b c(\'\\\\d\'+6(4)+\'\\\\d\',\'e\'),5[4]);f 2}(\'g h=i;g j=k;g l=h+j;m.n(l);\',o,p,\'q|3|h|d|i|4|r|s\'.t(\'|\'),g,{}))',62,30,'eval|function|p|a|c|k|e|d|while|if|replace|new|RegExp|b|g|return|0|1|2|3|4|5|6|7|10|8|var|document|write|split'.split('|'),0,{}))"""

    @Test fun unpackAllOpensNestedLayers() {
        assertEquals(radix10, PackedJs.unpack(nested))
        assertEquals(radix10Plain, PackedJs.unpackAll(nested))
    }

    @Test fun unpackAllReturnsNullWhenNothingToOpen() {
        assertNull(PackedJs.unpackAll("tidak ada apa-apa"))
    }
}
