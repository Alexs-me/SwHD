import 'dart:async';

import 'package:flutter/material.dart';

import '../theme/glass_theme.dart';
import 'download_screen.dart';
import 'history_screen.dart';
import 'home_tab.dart';
import 'studio_screen.dart';

class SplashScreen extends StatefulWidget {
  const SplashScreen({super.key});

  @override
  State<SplashScreen> createState() => _SplashScreenState();
}

class _SplashScreenState extends State<SplashScreen> {
  Timer? _timer;

  @override
  void initState() {
    super.initState();
    _timer = Timer(const Duration(milliseconds: 1500), () {
      Navigator.pushReplacement(context, MaterialPageRoute<void>(builder: (_) => const AppShell()));
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    body: Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Image.asset('assets/images/logo.png', width: 120),
          const SizedBox(height: 20),
          Text('Swhite', style: Theme.of(context).textTheme.displaySmall),
          const SizedBox(height: 6),
          const Text('Lebih dari sekadar pengunduh'),
          const SizedBox(height: 40),
          const SizedBox(width: 180, child: LinearProgressIndicator()),
          const SizedBox(height: 16),
          const Text('Unduh • Konversi • Kompres • SwHD', style: TextStyle(color: SwhiteTheme.muted, fontSize: 12)),
        ],
      ),
    ),
  );
}

class AppShell extends StatefulWidget {
  const AppShell({super.key});

  @override
  State<AppShell> createState() => _AppShellState();
}

class _AppShellState extends State<AppShell> {
  int _tab = 0;

  void _go(int tab) => setState(() => _tab = tab);

  @override
  Widget build(BuildContext context) => Scaffold(
    body: switch (_tab) {
      1 => const DownloadScreen(),
      2 => const StudioScreen(),
      3 => const HistoryScreen(),
      _ => HomeTab(onTab: _go),
    },
    bottomNavigationBar: NavigationBar(
      backgroundColor: const Color(0xE60B251D),
      indicatorColor: const Color(0xFF2F6B45),
      selectedIndex: _tab,
      onDestinationSelected: _go,
      destinations: const [
        NavigationDestination(icon: Icon(Icons.home_rounded), label: 'Home'),
        NavigationDestination(icon: Icon(Icons.download_rounded), label: 'Download'),
        NavigationDestination(icon: Icon(Icons.play_arrow_rounded), label: 'Studio'),
        NavigationDestination(icon: Icon(Icons.history_rounded), label: 'Riwayat'),
      ],
    ),
  );
}
