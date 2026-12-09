import { registerLocaleData } from '@angular/common';
import localeRu from '@angular/common/locales/ru';
import { bootstrapApplication } from '@angular/platform-browser';

import { AppShell } from './app/app';
import { appConfig } from './app/app.config';

registerLocaleData(localeRu, 'ru-RU');

bootstrapApplication(AppShell, appConfig).catch((error) => console.error(error));
