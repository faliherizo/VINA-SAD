import { registerRootComponent } from 'expo';

import { App } from './src/App';
import { preparerLeMediaNatif } from './src/services/media-natif';

preparerLeMediaNatif();
registerRootComponent(App);
