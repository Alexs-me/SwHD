import 'dart:convert';

import 'package:flutter/services.dart';

/// Bridge to SwhiteTools.kt, plus history and settings storage.
class Swhite {
  static const channel = MethodChannel('swhite/tools');

  static Future<T?> call<T>(String method, [Map<String, Object?>? args]) =>
      channel.invokeMethod<T>(method, args);

  static Map<String, dynamic> map(Object? value) =>
      Map<String, dynamic>.from(value! as Map);

  static Future<List<Map<String, dynamic>>> history() async {
    final raw = await call<String>('getStore', {'key': 'history'});
    if (raw == null) return [];
    return (jsonDecode(raw) as List).map(map).toList();
  }

  static Future<void> _write(List<Map<String, dynamic>> items) =>
      call('setStore', {'key': 'history', 'value': jsonEncode(items)});

  /// kind: status, convert or compress.
  static Future<void> addHistory(
    String kind,
    Map<String, dynamic> saved,
    String mime,
  ) async {
    final items = await history();
    items.insert(0, {
      'kind': kind,
      'uri': saved['uri'],
      'name': saved['name'],
      'size': saved['size'],
      'mime': mime,
      'time': DateTime.now().millisecondsSinceEpoch,
    });
    await _write(items.take(200).toList());
  }

  static Future<void> clearHistory() => _write([]);

  static Future<bool> notificationsOn() async =>
      await call<String>('getStore', {'key': 'notify'}) == 'true';

  static Future<void> setNotifications(bool on) async {
    if (on) await call('requestNotifications');
    await call('setStore', {'key': 'notify', 'value': '$on'});
  }

  static String size(num bytes) => bytes < 1024 * 1024
      ? '${(bytes / 1024).toStringAsFixed(1)} KB'
      : '${(bytes / (1024 * 1024)).toStringAsFixed(1)} MB';

  static String error(Object e) => e is PlatformException
      ? e.message ?? 'Terjadi kesalahan.'
      : 'Fitur ini hanya tersedia di perangkat Android.';
}
