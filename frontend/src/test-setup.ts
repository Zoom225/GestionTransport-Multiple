/// <reference types="vite/client" />
import 'zone.js';
import 'zone.js/testing';

import { TestBed } from '@angular/core/testing';
import {
  BrowserDynamicTestingModule,
  platformBrowserDynamicTesting
} from '@angular/platform-browser-dynamic/testing';

import { ɵresolveComponentResources } from '@angular/core';
import { beforeEach } from 'vitest';

// Vitest utilise le compilateur JIT. La compilation Angular vérifie séparément le SCSS.
const templates = import.meta.glob<string>('./app/features/**/pages/*.html', {
  query: '?raw', import: 'default', eager: true,
});

beforeEach(async () => {
  await ɵresolveComponentResources(async (url) => {
    if (url.endsWith('.scss')) return '';
    const matches = Object.keys(templates).filter(path => path.endsWith('/' + url.split('/').pop()));
    if (matches.length !== 1) throw new Error('Modèle absent ou ambigu : ' + url);
    return templates[matches[0]];
  });
});

TestBed.initTestEnvironment(
  BrowserDynamicTestingModule,
  platformBrowserDynamicTesting()
);
