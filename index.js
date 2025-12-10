import { NativeModules, NativeEventEmitter } from 'react-native';

const { UhfModule } = NativeModules;
const emitter = UhfModule ? new NativeEventEmitter(UhfModule) : null;

export default {
  init: () => UhfModule.init(),
  startScan: () => UhfModule.startScan(),
  startInventory: () => UhfModule.startInventory(),
  stopInventory: () => UhfModule.stopInventory(),
  setPower: (p) => UhfModule.setPower(p),
  close: () => UhfModule.close(),
  addClickListener: (cb) => emitter ? emitter.addListener('ClickScan', cb) : { remove: () => {} },
  addKeyDownListener: (cb) => emitter ? emitter.addListener('KeyScan', cb) : { remove: () => {} },
};
