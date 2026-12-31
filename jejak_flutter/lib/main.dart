import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'app/root.dart';
import 'app/services.dart';
import 'theme/jejak_colors.dart';
import 'theme/theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // Edge to edge with fully transparent system bars, like enableEdgeToEdge() in the Kotlin app.
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  SystemChrome.setSystemUIOverlayStyle(
    const SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      systemNavigationBarColor: Colors.transparent,
      systemNavigationBarDividerColor: Colors.transparent,
      systemNavigationBarContrastEnforced: false,
      systemStatusBarContrastEnforced: false,
    ),
  );
  // The system splash stays up while the database and settings open.
  final services = await AppServices.open();
  runApp(JejakApp(services: services));
}

class JejakApp extends StatelessWidget {
  const JejakApp({super.key, required this.services});
  final AppServices services;

  @override
  Widget build(BuildContext context) => ServicesScope(
    services: services,
    child: MaterialApp(
      title: 'Jejak',
      debugShowCheckedModeBanner: false,
      theme: jejakLightTheme,
      darkTheme: jejakDarkTheme,
      // System bar icons follow the theme: dark icons on paper, light icons on the dark background.
      builder: (context, child) => AnnotatedRegion<SystemUiOverlayStyle>(
        value: (context.isDark ? SystemUiOverlayStyle.light : SystemUiOverlayStyle.dark).copyWith(
          statusBarColor: Colors.transparent,
          systemNavigationBarColor: Colors.transparent,
          systemNavigationBarContrastEnforced: false,
        ),
        child: child!,
      ),
      home: const JejakRoot(),
    ),
  );
}
