import 'package:flutter_test/flutter_test.dart';
import 'package:swhite/app.dart';

void main() {
  testWidgets('splash lalu home dengan navigasi bawah', (tester) async {
    await tester.pumpWidget(const SwhiteApp());
    expect(find.text('Lebih dari sekadar pengunduh'), findsOneWidget);

    await tester.pump(const Duration(seconds: 2));
    await tester.pump(const Duration(seconds: 1));

    expect(find.text('Selamat datang di Swhite'), findsOneWidget);
    for (final label in ['Home', 'Download', 'Studio', 'Riwayat']) {
      expect(find.text(label), findsWidgets);
    }
  });
}
