import 'package:flutter/material.dart';

/// Minecraft-inspired visual system ported from the original SwCiputih UI.
/// WAstatus-main remains the source of all application, processing and bridge logic.
abstract final class StatusDropTheme {
  static const grass = Color(0xFF5E9B45);
  static const grassLight = Color(0xFF7BC45A);
  static const darkGreen = Color(0xFF315B2B);
  static const dirt = Color(0xFF795438);
  static const stone = Color(0xFF777777);
  static const deep = Color(0xFF171717);
  static const panel = Color(0xFF292929);
  static const elevated = Color(0xFF333333);
  static const slot = Color(0xFF1E1E1E);
  static const gold = Color(0xFFE5B94B);
  static const redstone = Color(0xFFD94A38);
  static const diamond = Color(0xFF4CC9C0);

  static ThemeData get light => _build(Brightness.light);
  static ThemeData get dark => _build(Brightness.dark);

  static ThemeData _build(Brightness brightness) {
    final darkMode = brightness == Brightness.dark;
    final scheme = ColorScheme(
      brightness: brightness,
      primary: grassLight,
      onPrimary: Colors.white,
      primaryContainer: darkGreen,
      onPrimaryContainer: Colors.white,
      secondary: gold,
      onSecondary: const Color(0xFF171717),
      secondaryContainer: dirt,
      onSecondaryContainer: Colors.white,
      tertiary: diamond,
      onTertiary: const Color(0xFF171717),
      error: redstone,
      onError: Colors.white,
      surface: darkMode ? deep : const Color(0xFFF1F0E8),
      onSurface: darkMode ? Colors.white : const Color(0xFF202020),
      surfaceContainerHighest: darkMode ? elevated : const Color(0xFFD9D6C9),
      outline: stone,
      outlineVariant: const Color(0xFF525252),
    );
    final base = ThemeData(
      useMaterial3: true,
      brightness: brightness,
      colorScheme: scheme,
      fontFamily: 'PlusJakartaSans',
      scaffoldBackgroundColor: scheme.surface,
      visualDensity: VisualDensity.standard,
    );
    final text = base.textTheme.copyWith(
      displaySmall: base.textTheme.displaySmall?.copyWith(fontFamily: 'Silkscreen', fontWeight: FontWeight.w700),
      headlineMedium: base.textTheme.headlineMedium?.copyWith(fontFamily: 'Silkscreen', fontWeight: FontWeight.w700, height: 1.25),
      headlineSmall: base.textTheme.headlineSmall?.copyWith(fontWeight: FontWeight.w800),
      titleLarge: base.textTheme.titleLarge?.copyWith(fontWeight: FontWeight.w800),
      titleMedium: base.textTheme.titleMedium?.copyWith(fontWeight: FontWeight.w700),
      bodyLarge: base.textTheme.bodyLarge?.copyWith(height: 1.45),
      bodyMedium: base.textTheme.bodyMedium?.copyWith(height: 1.4),
      labelLarge: base.textTheme.labelLarge?.copyWith(fontWeight: FontWeight.w800),
    );
    const square = RoundedRectangleBorder(borderRadius: BorderRadius.zero);
    return base.copyWith(
      textTheme: text,
      appBarTheme: AppBarTheme(
        backgroundColor: panel,
        foregroundColor: Colors.white,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        centerTitle: false,
        toolbarHeight: 68,
        titleTextStyle: text.titleLarge?.copyWith(fontFamily: 'Silkscreen', fontSize: 16, color: Colors.white),
      ),
      cardTheme: CardThemeData(
        color: panel,
        surfaceTintColor: Colors.transparent,
        shadowColor: Colors.black,
        elevation: 3,
        margin: EdgeInsets.zero,
        shape: const RoundedRectangleBorder(
          borderRadius: BorderRadius.zero,
          side: BorderSide(color: Color(0xFF525252), width: 2),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: grass,
          foregroundColor: Colors.white,
          minimumSize: const Size(48, 54),
          shape: square,
          textStyle: text.labelLarge,
          side: const BorderSide(color: Color(0xFF0E0E0E), width: 2),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: scheme.onSurface,
          minimumSize: const Size(48, 52),
          shape: square,
          side: const BorderSide(color: stone, width: 2),
        ),
      ),
      textButtonTheme: TextButtonThemeData(style: TextButton.styleFrom(shape: square)),
      iconButtonTheme: IconButtonThemeData(style: IconButton.styleFrom(shape: square)),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: slot,
        border: const OutlineInputBorder(borderRadius: BorderRadius.zero, borderSide: BorderSide(color: stone, width: 2)),
        enabledBorder: const OutlineInputBorder(borderRadius: BorderRadius.zero, borderSide: BorderSide(color: Color(0xFF525252), width: 2)),
        focusedBorder: const OutlineInputBorder(borderRadius: BorderRadius.zero, borderSide: BorderSide(color: grassLight, width: 2)),
      ),
      dialogTheme: const DialogThemeData(
        backgroundColor: panel,
        shape: square,
        titleTextStyle: TextStyle(fontFamily: 'Silkscreen', color: Colors.white, fontSize: 16),
      ),
      progressIndicatorTheme: const ProgressIndicatorThemeData(color: grassLight, linearMinHeight: 8),
      dividerTheme: const DividerThemeData(color: Color(0xFF525252), thickness: 1),
      snackBarTheme: const SnackBarThemeData(behavior: SnackBarBehavior.floating, shape: square, backgroundColor: panel),
    );
  }
}
