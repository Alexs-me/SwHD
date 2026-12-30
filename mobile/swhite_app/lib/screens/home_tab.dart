import 'package:flutter/material.dart';

import '../theme/glass_theme.dart';
import 'page.dart';
import 'settings_screen.dart';
import 'swhd_screen.dart';

class HomeTab extends StatelessWidget {
  const HomeTab({super.key, required this.onTab});
  final ValueChanged<int> onTab;

  void _push(BuildContext context, Widget page) =>
      Navigator.push(context, MaterialPageRoute<void>(builder: (_) => page));

  Widget _tile(IconData icon, String label, VoidCallback onTap) => Card(
    child: InkWell(
      borderRadius: BorderRadius.circular(22),
      onTap: onTap,
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(icon, size: 40, color: SwhiteTheme.mint),
          const SizedBox(height: 10),
          Text(label, textAlign: TextAlign.center),
        ],
      ),
    ),
  );

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Scaffold(
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(20, 16, 20, 24),
          children: [
            Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Halo, Pengguna 👋', style: text.titleMedium),
                      const Text('Selamat datang di Swhite'),
                    ],
                  ),
                ),
                IconButton(tooltip: 'Pengaturan', icon: const Icon(Icons.settings), onPressed: () => _push(context, const SettingsScreen())),
              ],
            ),
            const SizedBox(height: 18),
            Panel(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text('Solusi Lengkap\nuntuk Media Anda', style: text.headlineSmall),
                  const SizedBox(height: 8),
                  const Text('Download status, konversi video, kompresi file, dan banyak lagi.'),
                  const SizedBox(height: 12),
                  FilledButton.icon(onPressed: () => onTab(2), icon: const Icon(Icons.arrow_forward), label: const Text('Jelajahi Fitur')),
                ],
              ),
            ),
            Text('Fitur Utama', style: text.titleMedium),
            const SizedBox(height: 10),
            GridView.count(
              crossAxisCount: 2,
              mainAxisSpacing: 10,
              crossAxisSpacing: 10,
              childAspectRatio: 1.25,
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              children: [
                _tile(Icons.download_rounded, 'Download\nStatus WA', () => onTab(1)),
                _tile(Icons.movie_rounded, 'Studio\nVideo Tools', () => onTab(2)),
                _tile(Icons.diamond_outlined, 'SwHD\nTingkat Lanjut', () => _push(context, const SwhdScreen())),
                _tile(Icons.history_rounded, 'Riwayat\nAktivitas', () => onTab(3)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
