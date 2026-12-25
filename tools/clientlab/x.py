#!/usr/bin/env python3
# x.py key <keysym> | click <x> <y> [button] | move <x> <y> | type <text>   -- input to the client on display :77
import sys,time
from Xlib import X,XK,display
from Xlib.ext import xtest
d=display.Display(':77')
def key(name,hold=0.08):
    ks=XK.string_to_keysym(name); kc=d.keysym_to_keycode(ks)
    xtest.fake_input(d,X.KeyPress,kc); d.sync(); time.sleep(hold); xtest.fake_input(d,X.KeyRelease,kc); d.sync()
a=sys.argv[1:]
if a[0]=='key':
    for k in a[1:]: key(k); time.sleep(0.15)
elif a[0]=='hold': key(a[1],float(a[2]))
elif a[0]=='move': xtest.fake_input(d,X.MotionNotify,x=int(a[1]),y=int(a[2])); d.sync()
elif a[0]=='click':
    b=int(a[3]) if len(a)>3 else 1
    xtest.fake_input(d,X.MotionNotify,x=int(a[1]),y=int(a[2])); d.sync(); time.sleep(0.25)
    xtest.fake_input(d,X.ButtonPress,b); d.sync(); time.sleep(0.1); xtest.fake_input(d,X.ButtonRelease,b); d.sync()
elif a[0]=='btn':
    b=int(a[1]); xtest.fake_input(d,X.ButtonPress,b); d.sync(); time.sleep(0.12); xtest.fake_input(d,X.ButtonRelease,b); d.sync()
elif a[0]=='press':      # press <x> <y> <seconds>: hold the left button down on a spot
    xtest.fake_input(d,X.MotionNotify,x=int(a[1]),y=int(a[2])); d.sync(); time.sleep(0.25)
    xtest.fake_input(d,X.ButtonPress,1); d.sync(); time.sleep(float(a[3])); xtest.fake_input(d,X.ButtonRelease,1); d.sync()
