import 'package:flutter/material.dart';

import 'screens/shell.dart';
import 'theme/glass_theme.dart';

class SwhiteApp extends StatelessWidget {
  const SwhiteApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'Swhite',
    debugShowCheckedModeBanner: false,
    theme: SwhiteTheme.dark,
    // Latar di atas Navigator agar dipakai semua halaman.
    builder: (context, child) => GlassBackground(child: child ?? const SizedBox()),
    home: const SplashScreen(),
  );
}
