package cn.xzh.thermalassistant.calculation

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

class NistSourceIntegrityTest {
    @Test
    fun `NIST SRD 60 source tables retain reviewed hashes`() {
        val expected = mapOf(
            "b" to "6395190D2A532241CD873265DC03F8EF88D381B2654B981D24DDAEEF38F18C6B",
            "e" to "05C845DB38F635ACF3C2FD3769962221CAD3689278E7A43D59503086AA58AAE1",
            "j" to "4D03A5776C8803E33302F9E9F5ADA722526D56556BAE40C5B937FFF5402D3CF4",
            "k" to "68C0A67147AA0B360B4349D4BB88BCA2D6D83335CAAC15A6E124B1B955A40F03",
            "n" to "1F379812DE2173FF4BA97B65DE3FAE7AD47030DF06F20FCBBE9A7E8B6E006CE7",
            "r" to "5BCBAAEF38721C6B23BC280FA1AF1B1038EB7E45EF6B8C5AC3B8EEFE0F938594",
            "s" to "1A0948D856702CDF30AAE89F65C477C388E1164F7427FF388300D1C4A16E10C6",
            "t" to "A6EC77F4203279609EE75A5CEC5C681C898A80E0025CA861D2463E0F3684BD0D",
        )

        for ((type, expectedHash) in expected) {
            val resource = "/golden/nist-srd60/type_$type.tab.txt"
            val bytes = requireNotNull(javaClass.getResourceAsStream(resource)) { resource }.use { it.readBytes() }
            val actual = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02X".format(it) }
            assertEquals(expectedHash, actual, resource)
        }
    }
}
