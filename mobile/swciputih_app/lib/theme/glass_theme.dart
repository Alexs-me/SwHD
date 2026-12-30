import 'dart:ui';

import 'package:flutter/material.dart';

/// SwCiputih's translucent forest-glass visual system.
abstract final class SwCiputihTheme {
  static const forest = Color(0xFF0B241D);
  static const forestDeep = Color(0xFF061812);
  static const emerald = Color(0xFF9BBF8B);
  static const mint = Color(0xFFC6DDB8);
  static const glass = Color(0x332B5947);
  static const glassStrong = Color(0xAA183A2D);
  static const line = Color(0x55D7E8D8);
  static const muted = Color(0xFFB7C9BE);

  static ThemeData get light => _build(Brightness.light);
  static ThemeData get dark => _build(Brightness.dark);

  static ThemeData _build(Brightness brightness) {
    const scheme = ColorScheme(
      brightness: Brightness.dark,
      primary: emerald,
      onPrimary: Color(0xFF10271D),
      primaryContainer: Color(0xFF315B43),
      onPrimaryContainer: Colors.white,
      secondary: mint,
      onSecondary: Color(0xFF10271D),
      secondaryContainer: Color(0xFF244638),
      onSecondaryContainer: Colors.white,
      tertiary: Color(0xFFB4D7C4),
      onTertiary: Color(0xFF10271D),
      error: Color(0xFFFF9B91),
      onError: Color(0xFF35110D),
      surface: forest,
      onSurface: Color(0xFFF2F7F2),
      surfaceContainerHighest: Color(0xFF254638),
      outline: Color(0xFF8DA99A),
      outlineVariant: Color(0xFF456556),
    );
    final base = ThemeData(
      useMaterial3: true,
      brightness: Brightness.dark,
      colorScheme: scheme,
      fontFamily: 'PlusJakartaSans',
      scaffoldBackgroundColor: Colors.transparent,
      visualDensity: VisualDensity.standard,
    );
    final text = base.textTheme.copyWith(
      displaySmall: base.textTheme.displaySmall?.copyWith(fontWeight: FontWeight.w700),
      headlineMedium: base.textTheme.headlineMedium?.copyWith(fontWeight: FontWeight.w700, height: 1.2),
      headlineSmall: base.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w700),
      titleLarge: base.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w700),
      titleMedium: base.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w600),
      bodyLarge: base.textTheme.bodyLarge?.copyWith(height: 1.45),
      bodyMedium: base.textTheme.bodyMedium?.copyWith(height: 1.4),
      labelLarge: base.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w700),
    );
    final rounded = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(22),
      side: const BorderSide(color: line, width: 1),
    );
    return base.copyWith(
      textTheme: text,
      appBarTheme: AppBarTheme(
        backgroundColor: Colors.transparent,
        foregroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        scrolledUnderElevation: 0,
        centerTitle: false,
        toolbarHeight: 68,
        titleTextStyle: text.titleLarge?.copyWith(color: Colors.white),
      ),
      cardTheme: CardThemeData(
        color: glass,
        surfaceTintColor: Colors.transparent,
        shadowColor: Colors.black.withValues(alpha: .16),
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: rounded,
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: emerald,
          foregroundColor: const Color(0xFF10271D),
          minimumSize: const Size(48, 54),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
          textStyle: text.labelLarge,
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: Colors.white,
          minimumSize: const Size(48, 52),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18)),
          side: const BorderSide(color: line),
        ),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14))),
      ),
      iconButtonTheme: IconButtonThemeData(
        style: IconButton.styleFrom(backgroundColor: glass, foregroundColor: Colors.white),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: const Color(0x332D5142),
        contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 16),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(18), borderSide: const BorderSide(color: line)),
        enabledBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(18), borderSide: const BorderSide(color: line)),
        focusedBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(18), borderSide: const BorderSide(color: emerald, width: 1.5)),
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: const Color(0xF21A382C),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(26), side: const BorderSide(color: line)),
        titleTextStyle: const TextStyle(color: Colors.white, fontSize: 18, fontWeight: FontWeight.w700),
      ),
      progressIndicatorTheme: const ProgressIndicatorThemeData(color: mint, linearMinHeight: 6),
      dividerTheme: const DividerThemeData(color: line, thickness: 1),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        backgroundColor: const Color(0xF21A382C),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(18), side: const BorderSide(color: line)),
      ),
    );
  }
}

/// Ambient forest backdrop with blurred botanical-green light pools.
class GlassBackground extends StatelessWidget {
  const GlassBackground({super.key, required this.child});
  final Widget child;

  @override
  Widget build(BuildContext context) => Stack(
    fit: StackFit.expand,
    children: [
      const DecoratedBox(
        decoration: BoxDecoration(
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [Color(0xFF193D30), Color(0xFF0B251D), Color(0xFF061711)],
          ),
        ),
      ),
      Positioned(top: -110, right: -90, child: _Glow(size: 290, color: const Color(0x557DB58A))),
      Positioned(bottom: 70, left: -130, child: _Glow(size: 320, color: const Color(0x443B8060))),
      Positioned(top: 330, right: -130, child: _Glow(size: 250, color: const Color(0x333E8C65))),
      child,
    ],
  );
}

class _Glow extends StatelessWidget {
  const _Glow({required this.size, required this.color});
  final double size;
  final Color color;
  @override
  Widget build(BuildContext context) => ImageFiltered(
    imageFilter: ImageFilter.blur(sigmaX: 65, sigmaY: 65),
    child: Container(
      width: size,
      height: size,
      decoration: BoxDecoration(color: color, shape: BoxShape.circle),
    ),
  );
}
