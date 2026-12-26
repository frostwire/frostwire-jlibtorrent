// Copyright (c) 2026 Angel Leon
// Compile with the JNI target's C++ flags and link against the same libtorrent.
#include "../../../swig/i2p_dht.hpp"
#include <stdexcept>

using namespace jlt_i2p;

#define CHECK(expr) do { if (!(expr)) throw std::runtime_error(#expr); } while (false)

struct metadata {
    bool known = false, private_torrent = false;
    bool priv() const { return private_torrent; }
    bool is_valid() const { return known; }
};

struct torrent {
    metadata& info;
    metadata* torrent_file() const { return info.known ? &info : nullptr; }
};

struct connection {
    std::vector<std::string>& packets;
    bool is_disconnecting() const { return false; }
    void send_buffer(char const* data, int size) { packets.emplace_back(data, size); }
    void get_peer_info(lt::peer_info& info) const {
        lt::sha256_hash hash;
        for (int i = 0; i < 32; ++i) hash[i] = i + 1;
        info.set_i2p_destination(hash);
    }
};

int main()
{
    CHECK(allowed(true, false, 1));
    CHECK(!allowed(false, false, 1));
    CHECK(!allowed(true, true, 1));
    CHECK(!allowed(true, false, 0));
    CHECK(!allowed(true, false, 65535));

    std::string const valid = "d4:porti1e5:rporti2ee";
    CHECK(parse(valid) == 1);
    CHECK(parse(std::string("d4:porti65534e5:rporti65535ee")) == 65534);
    for (std::string bad : {"", "le", "de", "d4:porti1ee", "d4:porti0e5:rporti1ee",
            "d4:porti-1e5:rporti0ee", "d4:porti65535e5:rporti65536ee",
            "d4:porti4294967297e5:rporti4294967298ee", "d4:port1:15:rporti2ee",
            "d4:porti1e5:rporti3ee", "d4:porti01e5:rporti2ee",
            "d4:porti1e4:porti1e5:rporti2ee", "d4:porti1e5:rporti2eejunk",
            "d4:porti1e5:rporti2e1:xlllllleeeeeee",
            "d4:porti1e5:rporti2e1:xli1ei1ei1ei1ei1ei1ei1ei1ei1ei1ei1ei1eee"})
        CHECK(!parse(bad));
    for (std::size_t n = 0; n < valid.size(); ++n) CHECK(!parse(valid.substr(0, n)));
    auto padded = valid.substr(0, valid.size()-1) + "1:x";
    CHECK(parse(padded + "100:" + std::string(100, 'x') + "e") == 1);
    CHECK(!parse(padded + "101:" + std::string(101, 'x') + "e"));

    auto s = std::make_shared<state>();
    metadata info;
    std::vector<std::string> packets;
    peer<torrent, connection> p(s, {info}, {packets});
    lt::entry handshake;
    handshake["m"]["ut_metadata"] = 2;
    p.add_handshake(handshake);
    CHECK(!handshake["m"].find_key("i2p_dht"));
    std::string mapping = "d1:md7:i2p_dhti213eee";
    CHECK(p.on_extension_handshake(lt::bdecode(mapping)));
    CHECK(packets.empty());
    s->set_port(42);
    p.tick();
    CHECK(packets.empty());
    info.known = true;
    info.private_torrent = true;
    p.tick();
    CHECK(packets.empty());
    info.private_torrent = false;
    p.tick();
    p.tick();
    CHECK(packets.size() == 2);
    CHECK(packets[0].substr(6) == "d1:md7:i2p_dhti10e11:ut_metadatai2eee");
    CHECK(packets[1].substr(6) == "d4:porti42e5:rporti43ee");
    CHECK(packets[1][4] == 20 && std::uint8_t(packets[1][5]) == 213);
    CHECK(packets[1][3] == packets[1].size() - 4);

    peer<torrent, connection> ready(s, {info}, {packets});
    lt::entry initial;
    ready.add_handshake(initial);
    CHECK(initial["m"]["i2p_dht"].integer() == message_id);
    CHECK(ready.on_extension_handshake(lt::bdecode(mapping)));
    CHECK(packets.size() == 3 && packets[2] == packets[1]);

    // A peer connected while disabled can receive a later advertisement.
    s->set_port(0);
    peer<torrent, connection> late(s, {info}, {packets});
    lt::entry off;
    off["m"]["ut_metadata"] = 2;
    late.add_handshake(off);
    CHECK(!off["m"].find_key("i2p_dht"));
    CHECK(late.on_extension_handshake(lt::bdecode(mapping)));
    CHECK(packets.size() == 3);
    s->set_port(42);
    late.tick();
    CHECK(packets.size() == 5 && packets[4] == packets[1]);

    peer<torrent, connection> unsupported(s, {info}, {packets});
    unsupported.add_handshake(initial);
    for (std::string bad : {"de", "d1:md7:i2p_dhti0eee", "d1:md7:i2p_dhti256eee"}) {
        CHECK(unsupported.on_extension_handshake(lt::bdecode(bad)));
        unsupported.tick();
        CHECK(packets.size() == 5);
    }

    int const len = int(valid.size());
    CHECK(!p.on_extended(len, 213, valid));
    info.known = false;
    CHECK(p.on_extended(len, message_id, valid));
    info.known = true;
    info.private_torrent = true;
    CHECK(p.on_extended(len, message_id, valid));
    info.private_torrent = false;
    s->set_port(0);
    CHECK(p.on_extended(len, message_id, valid));
    s->set_port(42);
    CHECK(p.on_extended(129, message_id, valid));
    CHECK(p.on_extended(len, message_id, valid.substr(0, 2)));
    CHECK(s->count == 0);
    CHECK(p.on_extended(len, message_id, valid));
    CHECK(p.on_extended(len, message_id, valid));
    std::int8_t hash[32]{};
    CHECK(s->poll(hash, 32) == 1);
    for (int i = 0; i < 32; ++i) CHECK(hash[i] == i + 1);
    CHECK(!s->poll(hash, 32));

    for (int i = 1; i <= 129; ++i) s->push({{}, i});
    for (int i = 1; i <= 128; ++i) CHECK(s->poll(hash, 32) == i);
    CHECK(!s->poll(hash, 32));
    s->push({{}, 1});
    s->set_port(0);
    CHECK(!s->poll(hash, 32));
}
