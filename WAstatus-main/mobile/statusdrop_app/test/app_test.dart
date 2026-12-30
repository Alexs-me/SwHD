import 'package:flutter_test/flutter_test.dart';
import 'package:statusdrop/app.dart';

void main() {
  testWidgets('renders the SwCiputih Minecraft client without poster tutorials', (tester) async {
    await tester.pumpWidget(const SwCiputihApp());
    await tester.pumpAndSettle();

    expect(find.text('SwCiputih'), findsWidgets);
    expect(find.text('SwCiputih Minecraft'), findsOneWidget);
    expect(find.text('Select'), findsOneWidget);
    expect(find.text('Compress'), findsOneWidget);
    expect(find.text('Send'), findsOneWidget);
    expect(find.byTooltip('More options'), findsOneWidget);
    expect(find.text('Before you start'), findsNothing);
    expect(find.text('Post in full HD'), findsNothing);
    expect(find.text('Choose quality'), findsNothing);
  });
}
