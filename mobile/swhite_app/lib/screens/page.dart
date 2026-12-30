import 'package:flutter/material.dart';

import '../theme/glass_theme.dart';

/// Shared glass scaffold for every Swhite page.
class SwhitePage extends StatelessWidget {
  const SwhitePage({super.key, required this.title, required this.children, this.actions});
  final String title;
  final List<Widget> children;
  final List<Widget>? actions;

  @override
  Widget build(BuildContext context) => Scaffold(
    // Tidak transparan penuh supaya halaman di bawahnya tidak tembus.
    body: GlassBackground(
      child: SafeArea(
        child: Column(
          children: [
            AppBar(title: Text(title), actions: actions, primary: false),
            Expanded(
              child: ListView(padding: const EdgeInsets.fromLTRB(20, 8, 20, 32), children: children),
            ),
          ],
        ),
      ),
    ),
  );
}

/// Tombol utama lebar penuh.
class BigButton extends StatelessWidget {
  const BigButton({super.key, required this.icon, required this.label, required this.onPressed});
  final IconData icon;
  final String label;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) => SizedBox(
    width: double.infinity,
    child: FilledButton.icon(onPressed: onPressed, icon: Icon(icon), label: Text(label)),
  );
}

/// Panel kaca untuk satu kelompok isian.
class Panel extends StatelessWidget {
  const Panel({super.key, required this.child});
  final Widget child;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 14),
    child: Card(
      child: Padding(padding: const EdgeInsets.all(16), child: SizedBox(width: double.infinity, child: child)),
    ),
  );
}

/// Ikon besar bercahaya di bagian atas halaman alat.
class Hero3d extends StatelessWidget {
  const Hero3d({super.key, required this.icon, required this.text});
  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 20),
    child: Column(
      children: [
        Icon(icon, size: 110, color: SwhiteTheme.mint, shadows: const [Shadow(color: Color(0xAA5BD08A), blurRadius: 40)]),
        const SizedBox(height: 12),
        Text(text, textAlign: TextAlign.center),
      ],
    ),
  );
}

class MenuCard extends StatelessWidget {
  const MenuCard({super.key, required this.icon, required this.title, required this.subtitle, required this.onTap});
  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 12),
    child: Card(
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 8),
        leading: Icon(icon, size: 30, color: SwhiteTheme.mint),
        title: Text(title),
        subtitle: Text(subtitle),
        trailing: const Icon(Icons.chevron_right),
        onTap: onTap,
      ),
    ),
  );
}

void toast(BuildContext context, String text) => ScaffoldMessenger.of(context)
  ..hideCurrentSnackBar()
  ..showSnackBar(SnackBar(content: Text(text)));
