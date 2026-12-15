#ifndef LIBTORRENT_HPP
#define LIBTORRENT_HPP

#ifndef _WIN32
#include <dlfcn.h>
#endif

#include <stdexcept>
#include <string>
#include <vector>
#include <array>
#include <map>
#include <algorithm>
#include <iostream>
#include <set>

#include <boost/version.hpp>
#include <openssl/crypto.h>

// libtorrent's network and disk threads and WebTorrent's DTLS threads use OpenSSL at the same time. Built
// with no-threads, its locks are no-ops and its error queue is shared by all threads, which corrupts memory.
// SWIG parses this file without the OpenSSL headers, so it skips the check.
#if !defined(SWIG) && !defined(OPENSSL_THREADS)
#error "OpenSSL was built with no-threads: rebuild it with thread support (see swig/Dockerfile)"
#endif

//#include <boost/asio/ip/address.hpp>
//#include <boost/asio/ip/address_v4.hpp>
//#include <boost/asio/ip/address_v6.hpp>
//#include <boost/asio/ip/tcp.hpp>
//#include <boost/asio/ip/udp.hpp>

#include <libtorrent/aux_/cpuid.hpp>
#include <libtorrent/kademlia/ed25519.hpp>
#include <libtorrent/kademlia/item.hpp>
#include <libtorrent/aux_/enum_net.hpp>
#include <libtorrent/random.hpp>
#include <libtorrent/session_stats.hpp>
#include <libtorrent/session.hpp>
#include <libtorrent/aux_/session_settings.hpp>
#include <libtorrent/create_torrent.hpp>
#include <libtorrent/read_resume_data.hpp>
#include <libtorrent/write_resume_data.hpp>
#include <libtorrent/load_torrent.hpp>
#include <libtorrent/bencode.hpp>
#include <libtorrent/posix_disk_io.hpp>
#include <libtorrent/magnet_uri.hpp>
#include <libtorrent/time.hpp>
#include <libtorrent/aux_/bloom_filter.hpp>
#include <libtorrent/peer_connection_handle.hpp>

// libtorrent 2.1 moved bloom_filter into aux:: (internal API). FrostWire Android keeps a
// bloom_filter_256 of notified torrents, so the bindings keep wrapping it under its 2.0 name.
namespace libtorrent {
    template <int N>
    using bloom_filter = aux::bloom_filter<N>;
}

std::array<std::int8_t, 32> ed25519_create_seed() {
    auto seed = libtorrent::dht::ed25519_create_seed();
    return *reinterpret_cast<std::array<std::int8_t, 32>*>(&seed);
}

std::pair<std::vector<int8_t>, std::vector<int8_t>> ed25519_create_keypair(
    std::vector<int8_t>& seed) {
    using namespace libtorrent::dht;

    public_key pk;
    secret_key sk;

    std::array<char, 32> s;
    std::copy_n(seed.begin(), 32, s.begin());

    std::tie(pk, sk) = ed25519_create_keypair(s);

    return std::make_pair(std::vector<int8_t>(pk.bytes.begin(), pk.bytes.end()),
        std::vector<int8_t>(sk.bytes.begin(), sk.bytes.end()));
}

std::vector<int8_t> ed25519_sign(std::vector<int8_t>& msg,
    std::vector<int8_t>& pk, std::vector<int8_t>& sk) {
    using namespace libtorrent::dht;

    public_key pk1((char*)pk.data());
    secret_key sk1((char*)sk.data());

    signature sig = ed25519_sign({reinterpret_cast<char const*>(msg.data()), static_cast<long>(msg.size())},
        pk1, sk1);
    return std::vector<int8_t>(sig.bytes.begin(), sig.bytes.end());
}

bool ed25519_verify(std::vector<int8_t>& sig,
    std::vector<int8_t>& msg,
    std::vector<int8_t>& pk) {
    using namespace libtorrent::dht;

    signature sig1((char*)sig.data());
    public_key pk1((char*)pk.data());

    return ed25519_verify(sig1, {reinterpret_cast<char const*>(msg.data()), static_cast<long>(msg.size())}, pk1);
}

std::vector<int8_t> ed25519_add_scalar_public(std::vector<int8_t>& pk,
    std::vector<int8_t>& scalar) {
    using namespace libtorrent::dht;

    public_key pk1((char*)pk.data());

    std::array<char, 32> s;
    std::copy_n(scalar.begin(), 32, s.begin());

    public_key ret = ed25519_add_scalar(pk1, s);
    return std::vector<int8_t>(ret.bytes.begin(), ret.bytes.end());
}

std::vector<int8_t> ed25519_add_scalar_secret(std::vector<int8_t>& sk,
    std::vector<int8_t>& scalar) {
    using namespace libtorrent::dht;

    secret_key sk1((char*)sk.data());

    std::array<char, 32> s;
    std::copy_n(scalar.begin(), 32, s.begin());

    secret_key ret = ed25519_add_scalar(sk1, s);
    return std::vector<int8_t>(ret.bytes.begin(), ret.bytes.end());
}

std::vector<int8_t> ed25519_key_exchange(std::vector<int8_t>& pk,
    std::vector<int8_t>& sk) {
    using namespace libtorrent::dht;

    public_key pk1((char*)pk.data());
    secret_key sk1((char*)sk.data());

    std::array<char, 32> secret = ed25519_key_exchange(pk1, sk1);
    return std::vector<int8_t>(secret.begin(), secret.end());
}

struct alert_notify_callback {

    virtual ~alert_notify_callback() {
    }

    virtual void on_alert() {
    }
};

struct add_files_listener {

    virtual ~add_files_listener() {
    }

    virtual bool pred(std::string const& p) {
        return true;
    }
};

// libtorrent 2.1 replaced add_files(file_storage&, ...) with list_files(), which returns the files to
// pass to the create_torrent constructor. A null listener adds every file.
std::vector<libtorrent::create_file_entry> list_files_ex(std::string const& file,
                add_files_listener* listener, libtorrent::create_flags_t flags) {
    if (listener == nullptr) return libtorrent::list_files(file, flags);
    return libtorrent::list_files(file, std::bind(&add_files_listener::pred, listener, std::placeholders::_1), flags);
}

// Not sure how or why libtorrent4j is using this, the create_file_entry structure
// is not exposed in libtorrent RC-2.0 branch, so this is not wrapped. It's in a `64-bit-rates` branch
// https://github.com/arvidn/libtorrent/blob/64-bit-rates/include/libtorrent/create_torrent.hpp#L89
//struct list_files_listener
//{
//
//    virtual ~list_files_listener()
//    {}
//
//    virtual bool pred(std::string p)
//    {
//        return true;
//    }
//};
//
//std::vector<libtorrent::create_file_entry> list_files_ex(
//    std::string const& file,
//    list_files_listener* listener,libtorrent::create_flags_t flags)
//{
//    return libtorrent::list_files(
//        file,
//        std::bind(&list_files_listener::pred,
//                  listener,
//                  std::placeholders::_1),
//        flags);
//}


struct set_piece_hashes_listener {

    virtual ~set_piece_hashes_listener() {
    }

    virtual void progress(int i) {
    }

    void progress_index(libtorrent::piece_index_t i) {
        progress(static_cast<int>(i));
    }
};

void set_piece_hashes_ex(
    libtorrent::create_torrent& t,
    std::string const& p,
    set_piece_hashes_listener* listener,
    libtorrent::error_code& ec) {

    if (listener == nullptr) {
        std::cerr << "jlibtorrent::set_piece_hashes_ex: Warning: no listener was set or updated because a null pointer was passed." << std::endl;
        ec = boost::system::errc::make_error_code(boost::system::errc::invalid_argument);
        return;
    }

    set_piece_hashes(t, // create_torrent
        p, // path
        std::bind(&set_piece_hashes_listener::progress_index, listener, std::placeholders::_1), // progress listener
        ec); // error_code
}

void set_piece_hashes_posix_disk_io(
    libtorrent::create_torrent& t,
    std::string const& p,
    set_piece_hashes_listener* listener,
    libtorrent::error_code& ec) {

    if (listener == nullptr) {
        std::cerr << "jlibtorrent::set_piece_hashes_ex: Warning: no listener was set or updated because a null pointer was passed." << std::endl;
        ec = boost::system::errc::make_error_code(boost::system::errc::invalid_argument);
        return;
    }

    libtorrent::settings_pack sett;

    set_piece_hashes(t, // create_torrent
        p, // path
        sett, // settings_pack (libtorrent 2.1; aux::session_settings in 2.0)
        libtorrent::posix_disk_io_constructor, // disk io constructor type
        std::bind(&set_piece_hashes_listener::progress_index, listener, std::placeholders::_1), // progress listener
        ec); // error_code
}

int boost_version() {
    return BOOST_VERSION;
}

const char* boost_lib_version() {
    return BOOST_LIB_VERSION;
}

int openssl_version_number() {
    return OpenSSL_version_num();
}

const char* openssl_version_text() {
    return OpenSSL_version(OPENSSL_VERSION);
}

int find_metric_idx_s(std::string const& name) {
    return libtorrent::find_metric_idx(name);
}

void dht_put_item_cb(libtorrent::entry& e, std::array<char, 64>& sig, std::int64_t& seq,
    std::string salt, libtorrent::dht::public_key pk, libtorrent::dht::secret_key sk,
    libtorrent::entry data) {
    using namespace libtorrent::dht;

	e = data;
	std::vector<char> buf;
	bencode(std::back_inserter(buf), e);
	signature sign;
	++seq;
	sign = sign_mutable_item(buf, salt, sequence_number(seq), pk, sk);
    sig = sign.bytes;
}

libtorrent::add_torrent_params read_resume_data_ex(
  std::vector<std::int8_t> const& buffer,
  libtorrent::error_code& ec,
  libtorrent::load_torrent_limits const& cfg = {}) {
    return libtorrent::read_resume_data(
        {
        (char const*)&buffer[0],
        static_cast<long>(buffer.size())
        },
        ec, cfg);
}

std::vector<std::int8_t> write_resume_data_buf_ex(libtorrent::add_torrent_params const& atp) {
    auto v = libtorrent::write_resume_data_buf(atp);
    return {v.begin(), v.end()};
}

std::vector<std::int8_t> write_torrent_file_buf_ex(libtorrent::add_torrent_params const& atp) {
    auto v = libtorrent::write_torrent_file_buf(atp, {});
    return {v.begin(), v.end()};
}

// libtorrent 2.1 deprecated (ABI < 4) every torrent_info constructor that parses a .torrent file:
// load_torrent_buffer() returns the info dictionary in ti, and the rest of the file (trackers, web
// seeds, DHT nodes, comment, creator, creation date, v2 piece layers) in the add_torrent_params.
libtorrent::add_torrent_params load_torrent_buffer_ex(std::vector<std::int8_t> const& buffer,
    libtorrent::error_code& ec, libtorrent::load_torrent_limits const& cfg) {
    return libtorrent::load_torrent_buffer({reinterpret_cast<char const*>(buffer.data()),
        static_cast<std::ptrdiff_t>(buffer.size())}, ec, cfg);
}

libtorrent::add_torrent_params load_torrent_buffer_ex(std::vector<std::int8_t> const& buffer,
    libtorrent::error_code& ec) {
    return load_torrent_buffer_ex(buffer, ec, libtorrent::load_torrent_limits{});
}

// the same from native memory, e.g. a direct or memory-mapped java.nio.ByteBuffer
libtorrent::add_torrent_params load_torrent_buffer_ptr(std::int64_t buffer_ptr, int size,
    libtorrent::error_code& ec) {
    return libtorrent::load_torrent_buffer({reinterpret_cast<char const*>(buffer_ptr),
        static_cast<std::ptrdiff_t>(size)}, ec, libtorrent::load_torrent_limits{});
}

// Sets dst's torrent to the .torrent file loaded in src: its info dictionary, trackers, web seeds,
// DHT nodes, comment, creator, creation date and v2 piece layers. In libtorrent 2.1 torrent_info holds
// only the info dictionary, so adding a torrent with just ti would drop the rest of the .torrent file.
// This merges them the way libtorrent 2.0 merged a torrent_info's own trackers and web seeds with
// add_torrent_params': the .torrent's first, then dst's, unless resume data read into dst had its own
// list (read_resume_data() sets deprecated_override_trackers / _web_seeds), which then wins.
void add_torrent_file_ex(libtorrent::add_torrent_params& dst, libtorrent::add_torrent_params const& src) {
    namespace tf = libtorrent::torrent_flags;
    dst.ti = src.ti;
    if (!(dst.flags & tf::deprecated_override_trackers)) {
        std::vector<std::string> trackers = src.trackers;
        std::vector<int> tiers = src.tracker_tiers;
        tiers.resize(trackers.size(), 0);
        for (std::size_t i = 0; i < dst.trackers.size(); ++i) {
            if (std::find(trackers.begin(), trackers.end(), dst.trackers[i]) != trackers.end()) continue;
            trackers.push_back(dst.trackers[i]);
            tiers.push_back(i < dst.tracker_tiers.size() ? dst.tracker_tiers[i] : 0);
        }
        dst.trackers = std::move(trackers);
        dst.tracker_tiers = std::move(tiers);
    }
    if (!(dst.flags & tf::deprecated_override_web_seeds)) {
        std::vector<std::string> seeds = src.url_seeds;
        for (auto const& u : dst.url_seeds)
            if (std::find(seeds.begin(), seeds.end(), u) == seeds.end()) seeds.push_back(u);
        dst.url_seeds = std::move(seeds);
    }
    if (dst.dht_nodes.empty()) dst.dht_nodes = src.dht_nodes;
    if (dst.comment.empty()) dst.comment = src.comment;
    if (dst.created_by.empty()) dst.created_by = src.created_by;
    if (dst.creation_date == 0) dst.creation_date = src.creation_date;
    if (dst.merkle_trees.empty()) {
        dst.merkle_trees = src.merkle_trees;
        dst.merkle_tree_mask = src.merkle_tree_mask;
        dst.verified_leaf_hashes = src.verified_leaf_hashes;
    }
}

// libtorrent 2.1 removed torrent_handle::torrent_file_with_hashes() (deprecated, ABI < 4). Build the
// .torrent from the handle instead (its info dictionary, the v2 piece layers it has, its trackers and
// web seeds) and load it back, so write_torrent_file() can write it. A v2 file whose piece layer
// isn't complete yet (a magnet download) is left out: write_torrent_file() then fails for it, as
// create_torrent(torrent_file_with_hashes()) did in 2.0. Without metadata, ec is set.
libtorrent::add_torrent_params torrent_file_with_hashes_ex(libtorrent::torrent_handle const& th,
    libtorrent::error_code& ec) {
    std::shared_ptr<libtorrent::torrent_info const> ti = th.torrent_file();
    if (!ti || !ti->is_valid()) {
        ec = libtorrent::errors::torrent_missing_info;
        return {};
    }

    libtorrent::entry e;
    auto const info = ti->info_section();
    e["info"].preformatted().assign(info.data(), info.data() + info.size());

    std::vector<libtorrent::announce_entry> const trackers = th.trackers();
    if (!trackers.empty()) {
        e["announce"] = trackers.front().url;
        libtorrent::entry::list_type& tiers = e["announce-list"].list();
        int tier = -1;
        for (auto const& t : trackers) {
            if (tiers.empty() || t.tier != tier) {
                tiers.emplace_back(libtorrent::entry::list_type());
                tier = t.tier;
            }
            tiers.back().list().emplace_back(t.url);
        }
    }

    std::set<std::string> const url_seeds = th.url_seeds();
    if (!url_seeds.empty()) {
        libtorrent::entry::list_type& l = e["url-list"].list();
        for (auto const& u : url_seeds) l.emplace_back(u);
    }

    if (ti->v2()) {
        libtorrent::file_storage const& fs = ti->layout();
        std::vector<std::vector<libtorrent::sha256_hash>> const layers = th.piece_layers();
        libtorrent::entry::dictionary_type& pl = e["piece layers"].dict();
        for (libtorrent::file_index_t f : fs.file_range()) {
            int const i = static_cast<int>(f);
            if (fs.pad_file_at(f) || fs.file_size(f) <= fs.piece_length()) continue;
            if (i >= int(layers.size()) || int(layers[std::size_t(i)].size()) != fs.file_num_pieces(f)) continue;
            std::string& layer = pl[fs.root(f).to_string()].string();
            if (!layer.empty()) continue; // files with the same content share a root
            for (auto const& h : layers[std::size_t(i)]) layer += h.to_string();
        }
        if (pl.empty()) e.dict().erase("piece layers");
    }

    std::vector<char> buf;
    libtorrent::bencode(std::back_inserter(buf), e);
    return libtorrent::load_torrent_buffer(buf, ec, libtorrent::load_torrent_limits{});
}

// libtorrent 2.1 removed make_magnet_uri(torrent_handle const&) (deprecated, ABI < 4); this is the
// same link from the same blocking queries: info hashes, name, trackers and web seeds.
std::string make_magnet_uri_ex(libtorrent::torrent_handle const& th) {
    if (!th.is_valid()) return "";
    libtorrent::add_torrent_params atp;
    atp.info_hashes = th.info_hashes();
    atp.name = th.status(libtorrent::torrent_handle::query_name).name;
    for (auto const& t : th.trackers()) atp.trackers.push_back(t.url);
    for (auto const& u : th.url_seeds()) atp.url_seeds.push_back(u);
    return libtorrent::make_magnet_uri(atp);
}

libtorrent::add_torrent_params parse_magnet_uri(std::string const& uri, libtorrent::error_code& ec) {
    return libtorrent::parse_magnet_uri(uri, ec);
}

// enum_net functions, very useful for networking
struct ip_interface
{
    libtorrent::address interface_address;
    libtorrent::address netmask;
    std::vector<std::int8_t> name;
    std::vector<std::int8_t> friendly_name;
    std::vector<std::int8_t> description;
    bool preferred;
};

struct ip_route
{
    libtorrent::address destination;
    libtorrent::address netmask;
    libtorrent::address gateway;
    libtorrent::address source_hint;
    std::vector<std::int8_t> name;
    int mtu;
};


std::vector<ip_interface> enum_net_interfaces(libtorrent::session* s)
{
    std::vector<ip_interface> ret;
    boost::system::error_code ec;
    auto v = libtorrent::aux::enum_net_interfaces(s->get_context(), ec);
    for (auto& e : v)
    {
        ip_interface iface;
        iface.interface_address = e.interface_address;
        iface.netmask = e.netmask;
        iface.name = {e.name, e.name + sizeof(e.name)};
        iface.friendly_name = {e.friendly_name, e.friendly_name + sizeof(e.friendly_name)};
        iface.description = {e.description, e.description + sizeof(e.description)};
        iface.preferred = e.preferred;
        ret.push_back(iface);
    }
    return ret;
}

std::vector<ip_route> enum_routes(libtorrent::session* s)
{
    std::vector<ip_route> ret;
    boost::system::error_code ec;
    auto v = libtorrent::aux::enum_routes(s->get_context(), ec);
    for (auto& e : v)
    {
        ip_route r;
        r.destination = e.destination;
        r.netmask = e.netmask;
        r.gateway = e.gateway;
        r.source_hint = e.source_hint;
        r.name = {e.name, e.name + sizeof(e.name)};
        r.mtu = e.mtu;
        ret.push_back(r);
    }
    return ret;
}

void mem_copy(std::vector<std::int8_t> source
    , char* target, std::size_t target_size) {
    std::memset(target, 0, target_size);
    std::memcpy(target, source.data(), std::min(source.size(), target_size));
}

void copy_byte_vector_to_char_array(std::vector<std::int8_t> source, char* target, const unsigned int target_size) {
  std::memset(target, 0, target_size);
  for (unsigned int i=0; i < source.size() || i <= target_size; i++) {
    target[i] = source[i];
  }
}

libtorrent::address get_gateway(ip_interface const& iface
    , std::vector<ip_route>& routes)
{
    libtorrent::aux::ip_interface lt_iface{};
    lt_iface.interface_address = iface.interface_address;
    lt_iface.netmask = iface.netmask;
    lt_iface.preferred = iface.preferred;

    mem_copy(iface.name, lt_iface.name, 64);
    mem_copy(iface.friendly_name, lt_iface.friendly_name, 128);
    mem_copy(iface.description, lt_iface.description, 128);

    std::vector<libtorrent::aux::ip_route> lt_routes;
    for (auto const& r : routes) {
        libtorrent::aux::ip_route lt_ip_route{};
        lt_ip_route.destination = r.destination;
        lt_ip_route.netmask = r.netmask;
        lt_ip_route.gateway = r.gateway;
        lt_ip_route.source_hint = r.source_hint;
        lt_ip_route.mtu = r.mtu;
        mem_copy(r.name, lt_ip_route.name, 64);
        lt_routes.push_back(lt_ip_route);
    }

    return libtorrent::aux::get_gateway(lt_iface, lt_routes)
        .value_or(libtorrent::address{});
}

std::string device_for_address(libtorrent::session* s
    , libtorrent::address addr, boost::system::error_code& ec)
{
    return libtorrent::aux::device_for_address(addr, s->get_context(), ec);
}

struct list_files_listener
{

    virtual ~list_files_listener()
    {}

    virtual bool pred(std::string p)
    {
        return true;
    }
};

// true if this native library was built with WebTorrent (wss:// trackers, WebRTC peers)
bool webtorrent_supported()
{
    return TORRENT_USE_RTC != 0;
}

bool arm_neon_support()
{
    return libtorrent::aux::arm_neon_support;
}

#if defined TORRENT_ANDROID || defined TORRENT_BSD
#define WRAP_POSIX 1
#else
#define WRAP_POSIX 0
#endif

struct posix_stat_t {
    int64_t size;
    int64_t atime;
    int64_t mtime;
    int64_t ctime;
    int mode;
};

#if WRAP_POSIX
void* get_libc() {
#if defined TORRENT_ANDROID
    static void* h = dlopen("libc.so", RTLD_NOW);
#elif defined TORRENT_BSD
    static void* h = dlopen("libc.dylib", RTLD_NOW);
#else
    static void* h = nullptr;
#endif
    return h;
}

int posix_open(const char* path, int flags, mode_t mode) {
    typedef int func_t(const char*, int, ...);
    static func_t* f = (func_t*) dlsym(get_libc(), "open");
#if defined TORRENT_ANDROID
    flags |= O_LARGEFILE;
#endif
    return (*f)(path, flags, mode);
}

int posix_stat(const char *path, struct ::stat *buf) {
    typedef int func_t(const char*, struct ::stat*);
#if defined TORRENT_ANDROID && __ANDROID_API__ < 21
    static func_t* f = (func_t*) dlsym(get_libc(), "stat");
#else
    static func_t* f = (func_t*) dlsym(get_libc(), "stat64");
#endif
    return (*f)(path, buf);
}

int posix_mkdir(const char *path, mode_t mode) {
    typedef int func_t(const char*, mode_t);
    static func_t* f = (func_t*) dlsym(get_libc(), "mkdir");
    return (*f)(path, mode);
}

int posix_rename(const char *oldpath, const char *newpath) {
    typedef int func_t(const char*, const char*);
    static func_t* f = (func_t*) dlsym(get_libc(), "rename");
    return (*f)(oldpath, newpath);
}

int posix_remove(const char *path) {
    typedef int func_t(const char*);
    static func_t* f = (func_t*) dlsym(get_libc(), "remove");
    return (*f)(path);
}
#endif

struct posix_wrapper {

    virtual ~posix_wrapper() {
    }

    virtual int open(const char* path, int flags, int mode) {
#if WRAP_POSIX
        return posix_open(path, flags, mode);
#else
        return -1;
#endif
    }

    virtual int stat(const char *path, posix_stat_t *buf) {
#if WRAP_POSIX
        struct ::stat t;
        int r = posix_stat(path, &t);
        buf->size = t.st_size;
        buf->atime = t.st_atime;
        buf->mtime = t.st_mtime;
        buf->ctime = t.st_ctime;
        buf->mode = t.st_mode;
        return r;
#else
        return -1;
#endif
    }

    virtual int mkdir(const char *path, int mode) {
#if WRAP_POSIX
        return posix_mkdir(path, mode);
#else
        return -1;
#endif
    }

    virtual int rename(const char *oldpath, const char *newpath) {
#if WRAP_POSIX
        return posix_rename(oldpath, newpath);
#else
        return -1;
#endif
    }

    virtual int remove(const char *path) {
#if WRAP_POSIX
        return posix_remove(path);
#else
        return -1;
#endif
    }
};

posix_wrapper* g_posix_wrapper = NULL;

void set_posix_wrapper(posix_wrapper *obj) {
    g_posix_wrapper = obj;
}

#if WRAP_POSIX
extern "C" {

int open(const char *path, int flags, ...) {
    mode_t mode = 0;
    if (flags & O_CREAT) {
        va_list v;
        va_start(v, flags);
        mode = (mode_t) va_arg(v, int);
        va_end(v);
    }

    return g_posix_wrapper != NULL ?
           g_posix_wrapper->open(path, flags, mode) :
           posix_open(path, flags, mode);
}

int stat(const char *path, struct ::stat *buf) {
    if (g_posix_wrapper != NULL) {
        posix_stat_t t;
        int r = g_posix_wrapper->stat(path, &t);
        buf->st_size = t.size;
        buf->st_atime = t.atime;
        buf->st_mtime = t.mtime;
        buf->st_ctime = t.ctime;
        buf->st_mode = t.mode;
        return r;
    } else {
        return posix_stat(path, buf);
    }
}

int mkdir(const char *path, mode_t mode) {
    return g_posix_wrapper != NULL ?
           g_posix_wrapper->mkdir(path, mode) :
           posix_mkdir(path, mode);
}

int rename(const char *oldpath, const char *newpath) {
    return g_posix_wrapper != NULL ?
           g_posix_wrapper->rename(oldpath, newpath) :
           posix_rename(oldpath, newpath);
}

int remove(const char *path) {
    return g_posix_wrapper != NULL ?
           g_posix_wrapper->remove(path) :
           posix_remove(path);
}

#if defined(__ANDROID__) || defined(ANDROID)
ssize_t getrandom(void* __buffer, size_t __buffer_size, unsigned int __flags) {
    libtorrent::aux::random_bytes({static_cast<char*>(__buffer), static_cast<std::ptrdiff_t>(__buffer_size)});
    return __buffer_size;
}
#endif // defined(__ANDROID__) || defined(ANDROID)

} // extern "C"
#endif

#endif
