import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:swciputih/app.dart';

void main() {
  testWidgets('renders SwCiputih glassmorphism home', (tester) async {
    await tester.view.setPhysicalSize(const Size(900, 1600));
    await tester.view.setDevicePixelRatio(1);
    addTearDown(tester.view.resetPhysicalSize);
    addTearDown(tester.view.resetDevicePixelRatio);

    await tester.pumpWidget(const SwCiputihApp());
    await tester.pump();

    expect(find.text('SwCiputih'), findsOneWidget);
    expect(find.text('WhatsApp Status, made simple'), findsOneWidget);
    expect(find.text('Choose videos'), findsWidgets);
    expect(find.text('Choose photos'), findsOneWidget);
    expect(find.byTooltip('More options'), findsOneWidget);
  });
}
