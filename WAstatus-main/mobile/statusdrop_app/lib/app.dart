import 'package:flutter/material.dart';

import 'screens/home_screen.dart';
import 'theme/swciputih_theme.dart';
import 'widgets/update_gate.dart';

class SwCiputihApp extends StatelessWidget {
  const SwCiputihApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'SwCiputih',
    debugShowCheckedModeBanner: false,
    theme: SwCiputihTheme.light,
    darkTheme: SwCiputihTheme.dark,
    themeMode: ThemeMode.dark,
    // Above the Navigator, so the update screen also covers pushed screens.
    builder: (context, child) => UpdateGate(child: child ?? const SizedBox()),
    home: const HomeScreen(),
  );
}
