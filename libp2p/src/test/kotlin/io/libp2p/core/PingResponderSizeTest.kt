package io.libp2p.core

import io.libp2p.core.dsl.HostBuilder
import io.libp2p.core.mux.StreamMuxerProtocol
import io.libp2p.protocol.Ping
import io.libp2p.security.tls.TlsSecureChannel
import io.libp2p.transport.tcp.TcpTransport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class PingResponderSizeTest {
    @ParameterizedTest
    @CsvSource("32, 31", "32, 33", "32, 500", "500, 32", "204800, 32", "32, 204801")
    fun `responder echoes requests independently of its configured ping size`(responderSize: Int, requestSize: Int) {
        val client = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .build()
        val server = HostBuilder()
            .transport(::TcpTransport)
            .secureChannel(TlsSecureChannel::ECDSA)
            .muxer(StreamMuxerProtocol::getYamux)
            .protocol(Ping(responderSize))
            .listen("/ip4/127.0.0.1/tcp/0")
            .build()
        try {
            client.start().get(5, TimeUnit.SECONDS)
            server.start().get(5, TimeUnit.SECONDS)
            val connection = client.network.connect(server.peerId, server.listenAddresses().single())
                .get(5, TimeUnit.SECONDS)
            val controller = connection.muxerSession().createStream(Ping(requestSize)).controller
                .get(5, TimeUnit.SECONDS)
            // Each reply must complete before another request can supply any missing bytes.
            repeat(10) {
                assertThatCode {
                    assertThat(controller.ping().get(5, TimeUnit.SECONDS)).isGreaterThanOrEqualTo(0)
                }.describedAs("A %s-byte responder must echo a complete %s-byte request", responderSize, requestSize)
                    .doesNotThrowAnyException()
            }
            assertThat(connection.closeFuture().isDone).isFalse()
        } finally {
            CompletableFuture.allOf(client.stop(), server.stop()).get(5, TimeUnit.SECONDS)
        }
    }
}
