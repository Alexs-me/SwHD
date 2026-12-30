import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../edition.dart';
import '../services/native_video_service.dart';
import '../services/swhite_service.dart';
import 'page.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key});

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  bool _notify = false;
  int _cache = 0;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final notify = await Swhite.notificationsOn();
      final cache = await Swhite.call<int>('cacheSize') ?? 0;
      if (!mounted) return;
      setState(() {
        _notify = notify;
        _cache = cache;
      });
    } catch (_) {
      // Not on Android (tests): keep the defaults.
    }
  }

  Future<void> _guard(Future<Object?> Function() work, [String? done]) async {
    try {
      await work();
      await _load();
      if (mounted && done != null) toast(context, done);
    } catch (e) {
      if (mounted) toast(context, Swhite.error(e));
    }
  }

  void _notifySheet() => showModalBottomSheet<void>(
    context: context,
    builder: (sheet) => SwitchListTile(
      title: const Text('Notifikasi'),
      subtitle: const Text('Beri tahu saat proses selesai'),
      value: _notify,
      onChanged: (v) {
        Navigator.pop(sheet);
        _guard(() => Swhite.setNotifications(v), v ? 'Notifikasi aktif.' : 'Notifikasi mati.');
      },
    ),
  );

  @override
  Widget build(BuildContext context) => SwhitePage(
    title: 'Pengaturan',
    children: [
      Panel(
        child: Row(
          children: [
            Image.asset('assets/images/logo.png', width: 68),
            const SizedBox(width: 16),
            Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text('Swhite', style: Theme.of(context).textTheme.titleLarge),
                const Text('v$appVersionName'),
              ],
            ),
          ],
        ),
      ),
      MenuCard(icon: Icons.dark_mode, title: 'Tema Aplikasi', subtitle: 'Gelap • Hijau', onTap: () => toast(context, 'Tema Swhite selalu gelap hijau (DM owner kalau mau beda tema).')),
      MenuCard(icon: Icons.notifications, title: 'Notifikasi', subtitle: _notify ? 'Aktif' : 'Mati', onTap: _notifySheet),
      MenuCard(
        icon: Icons.storage,
        title: 'Penyimpanan',
        subtitle: 'File sementara ${Swhite.size(_cache)} • ketuk untuk bersihkan',
        onTap: () => _guard(() => Swhite.call('clearToolCache'), 'File sementara dibersihkan.'),
      ),
      MenuCard(
        icon: Icons.lock,
        title: 'Privasi',
        subtitle: 'Ketuk untuk cabut akses folder status',
        onTap: () => _guard(() => Swhite.call('revokeStatusAccess'), 'Akses folder status dicabut.'),
      ),
      MenuCard(
        icon: Icons.info,
        title: 'Tentang Aplikasi',
        subtitle: 'Informasi & lisensi',
        onTap: () => showAboutDialog(
          context: context,
          applicationName: 'Swhite',
          applicationVersion: appVersionName,
          applicationLegalese: 'Dibuat oleh Ahmad Abqory Mudabighi, seorang mahasiswa dari '
              'Universitas Ibn Khaldun Bogor. Project Lisensi GPL-3.0.',
        ),
      ),
      BigButton(icon: Icons.logout, label: 'Keluar Aplikasi', onPressed: SystemNavigator.pop),
      const SizedBox(height: 16),
      InkWell(
        onTap: () => _guard(() => NativeVideoService().openExternalUrl(Uri.parse('https://www.instagram.com/abqoryme'))),
        child: const Padding(
          padding: EdgeInsets.all(12),
          child: Text('©abqoryme', textAlign: TextAlign.center, style: TextStyle(fontFamily: 'GreatVibes', fontSize: 34)),
        ),
      ),
    ],
  );
}
