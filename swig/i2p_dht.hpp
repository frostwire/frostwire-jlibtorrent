// Copyright (c) 2026 Angel Leon
#pragma once

#include <libtorrent/aux_/peer_connection.hpp>
#include <libtorrent/aux_/socket_type.hpp>
#include <libtorrent/bdecode.hpp>
#include <libtorrent/bencode.hpp>
#include <libtorrent/extensions.hpp>
#include <libtorrent/peer_connection_handle.hpp>
#include <libtorrent/peer_info.hpp>
#include <libtorrent/session_handle.hpp>
#include <libtorrent/torrent_info.hpp>
#include <array>
#include <cstring>
#include <mutex>

namespace jlt_i2p {
namespace lt = libtorrent;

// bt_peer_connection reserves 3,4,7,8. ut_pex, ut_metadata and i2p_pex use 1,2,9.
constexpr int message_id = 10;
constexpr int max_size = 128;

inline int parse(lt::span<char const> body)
{
    if (body.empty() || body.size() > max_size) return 0;
    lt::error_code ec;
    auto dict = lt::bdecode(body, ec, nullptr, 4, 16);
    if (ec || dict.type() != lt::bdecode_node::dict_t
        || dict.data_section().size() != body.size()) return 0;
    char error[64];
    if (dict.has_soft_error(error)) return 0;
    auto const port = dict.dict_find_int_value("port");
    return port > 0 && port < 65535 && dict.dict_find_int_value("rport") == port + 1
        ? int(port) : 0;
}

inline bool allowed(bool metadata, bool priv, int port)
{
    return metadata && !priv && port > 0 && port < 65535;
}

struct contact {
    lt::sha256_hash hash;
    int port;
};

struct state {
    // Java may wait for a native operation. Network callbacks only try the lock.
    std::mutex mutex;
    int port = 0;
    std::array<contact, 128> queue{};
    std::size_t head = 0, count = 0;

    void set_port(int value)
    {
        std::lock_guard lock(mutex);
        port = value > 0 && value < 65535 ? value : 0;
        if (!port) count = 0;
    }

    int poll(std::int8_t* dest, std::size_t size)
    {
        std::lock_guard lock(mutex);
        if (!count || size != 32) return 0;
        auto const& c = queue[head];
        std::memcpy(dest, c.hash.data(), 32);
        head = (head + 1) % queue.size();
        --count;
        return c.port;
    }

    void push(contact const& c)
    {
        if (count == queue.size()) return;
        queue[(head + count++) % queue.size()] = c;
    }
};

inline std::string frame(int id, lt::entry const& body)
{
    std::string packet(6, '\0');
    packet[4] = 20; // BEP 10
    packet[5] = char(id);
    lt::bencode(std::back_inserter(packet), body);
    auto const length = packet.size() - 4;
    for (int i = 0; i < 4; ++i) packet[3 - i] = char(length >> (8 * i));
    return packet;
}

template<class Torrent, class Connection>
struct peer final : lt::peer_plugin {
    peer(std::shared_ptr<state> s, Torrent t, Connection c)
        : shared(std::move(s)), torrent(t), connection(c) {}

    bool enabled() const
    {
        if (!shared->port) return false;
        auto info = torrent.torrent_file();
        return allowed(info && info->is_valid(), info && info->priv(), shared->port);
    }

    void add_handshake(lt::entry& h) noexcept override try {
        std::unique_lock lock(shared->mutex, std::try_to_lock);
        if (lock && enabled()) {
            h["m"]["i2p_dht"] = message_id;
            advertised = true;
        } else {
            // Some peers replace their entire mapping on a BEP 10 update.
            // Preserve the extensions already registered by libtorrent.
            if (auto m = h.find_key("m")) update["m"] = *m;
            if (auto size = h.find_key("metadata_size")) update["metadata_size"] = *size;
        }
    } catch (...) {}

    bool on_extension_handshake(lt::bdecode_node const& h) noexcept override try {
        auto m = h.dict_find_dict("m");
        if (m && m.dict_find("i2p_dht")) {
            auto id = m.dict_find_int_value("i2p_dht");
            remote_id = id > 0 && id <= 255 ? int(id) : 0;
        }
        handshake = true;
        tick();
        return true;
    } catch (...) { return true; }

    // Also handles metadata arriving after BEP 10 and enabling an existing peer.
    void tick() noexcept override try {
        if (!handshake || connection.is_disconnecting()) return;
        std::unique_lock lock(shared->mutex, std::try_to_lock);
        if (!lock || (advertised && (!remote_id || sent == shared->port)) || !enabled()) return;
        if (!advertised) {
            update["m"]["i2p_dht"] = message_id;
            auto packet = frame(0, update);
            connection.send_buffer(packet.data(), int(packet.size()));
            advertised = true;
            update = lt::entry{};
        }
        if (remote_id && sent != shared->port) {
            lt::entry body;
            body["port"] = shared->port;
            body["rport"] = shared->port + 1;
            auto packet = frame(remote_id, body);
            connection.send_buffer(packet.data(), int(packet.size()));
            sent = shared->port;
        }
    } catch (...) {}

    bool on_extended(int length, int id, lt::span<char const> body) noexcept override try {
        if (id != message_id) return false;
        if (reported || !advertised || length <= 0 || length > max_size
            || body.size() != length) return true;
#if TORRENT_USE_I2P
        std::unique_lock lock(shared->mutex, std::try_to_lock);
        if (!lock || !enabled()) return true;
        int const port = parse(body);
        if (!port) return true;
        lt::peer_info info;
        connection.get_peer_info(info);
        auto hash = info.i2p_destination();
        if ((info.flags & lt::peer_info::i2p_socket) && !hash.is_all_zeros()) {
            shared->push({hash, port});
            reported = true;
        }
#endif
        return true;
    } catch (...) { return true; }

    std::shared_ptr<state> shared;
    Torrent torrent;
    Connection connection;
    lt::entry update;
    int remote_id = 0, sent = 0;
    bool handshake = false, advertised = false, reported = false;
};

struct torrent_plugin final : lt::torrent_plugin {
    torrent_plugin(std::shared_ptr<state> s, lt::torrent_handle t)
        : shared(std::move(s)), torrent(t) {}

    std::shared_ptr<lt::peer_plugin> new_connection(lt::peer_connection_handle const& c) noexcept override try {
#if TORRENT_USE_I2P
        if (c.type() != lt::connection_type::bittorrent) return {};
        // remote() is TCP-only in 2.1. Check the transport as i2p_pex does.
        // Incoming peers are not attached yet, so get_peer_info() is unsafe here.
        auto pc = c.native_handle();
        if (pc && lt::aux::is_i2p(pc->get_socket())) {
            using plugin_type = peer<lt::torrent_handle, lt::peer_connection_handle>;
            return std::make_shared<plugin_type>(shared, torrent, c);
        }
#endif
        return {};
    } catch (...) { return {}; }

    std::shared_ptr<state> shared;
    lt::torrent_handle torrent;
};

struct plugin final : lt::plugin {
    explicit plugin(std::shared_ptr<state> s) : shared(std::move(s)) {}

    std::shared_ptr<lt::torrent_plugin> new_torrent(lt::torrent_handle const& t,
            lt::client_data_t) noexcept override try {
        auto info = t.torrent_file();
        if (info && info->priv()) return {};
        return std::make_shared<torrent_plugin>(shared, t);
    } catch (...) { return {}; }

    std::shared_ptr<state> shared;
};
}

class i2p_dht_ports {
    std::shared_ptr<jlt_i2p::state> shared = std::make_shared<jlt_i2p::state>();
public:
    explicit i2p_dht_ports(libtorrent::session_handle& session)
    {
        session.add_extension(std::make_shared<jlt_i2p::plugin>(shared));
    }

    void set_port(int port) { shared->set_port(port); }
    int poll(std::int8_t* dest, std::size_t size) { return shared->poll(dest, size); }
};
