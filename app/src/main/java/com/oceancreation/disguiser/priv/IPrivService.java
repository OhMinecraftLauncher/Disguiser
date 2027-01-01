package com.oceancreation.disguiser.priv;

import android.content.IntentSender;
import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Hand-written Binder interface (no AIDL code generation).
 *
 * Implemented inside the Dhizuku (device owner) process by {@link DhizukuUserService}.
 * The service only SUBMITS PackageInstaller sessions; results are delivered back to our
 * own process through the IntentSender created on the client side (a manifest receiver).
 *
 * install / uninstall return "SUBMITTED" on success, otherwise "ERR:...".
 */
public interface IPrivService extends IInterface {

    String install(byte[] apk, String packageName, String token, IntentSender sender) throws RemoteException;

    String uninstall(String packageName, String token, IntentSender sender) throws RemoteException;

    abstract class Stub extends Binder implements IPrivService {

        private static final String DESCRIPTOR = "com.oceancreation.disguiser.priv.IPrivService";
        static final int TRANSACTION_install = IBinder.FIRST_CALL_TRANSACTION;
        static final int TRANSACTION_uninstall = IBinder.FIRST_CALL_TRANSACTION + 1;

        public Stub() {
            this.attachInterface(this, DESCRIPTOR);
        }

        public static IPrivService asInterface(IBinder obj) {
            if (obj == null) return null;
            IInterface local = obj.queryLocalInterface(DESCRIPTOR);
            if (local instanceof IPrivService) return (IPrivService) local;
            return new Proxy(obj);
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            switch (code) {
                case INTERFACE_TRANSACTION:
                    reply.writeString(DESCRIPTOR);
                    return true;
                case TRANSACTION_install: {
                    data.enforceInterface(DESCRIPTOR);
                    byte[] apk = data.createByteArray();
                    String pkg = data.readString();
                    String token = data.readString();
                    IntentSender sender = IntentSender.CREATOR.createFromParcel(data);
                    String result = install(apk, pkg, token, sender);
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                case TRANSACTION_uninstall: {
                    data.enforceInterface(DESCRIPTOR);
                    String pkg = data.readString();
                    String token = data.readString();
                    IntentSender sender = IntentSender.CREATOR.createFromParcel(data);
                    String result = uninstall(pkg, token, sender);
                    reply.writeNoException();
                    reply.writeString(result);
                    return true;
                }
                default:
                    return super.onTransact(code, data, reply, flags);
            }
        }

        private static final class Proxy implements IPrivService {
            private final IBinder remote;

            Proxy(IBinder remote) {
                this.remote = remote;
            }

            @Override
            public IBinder asBinder() {
                return remote;
            }

            @Override
            public String install(byte[] apk, String packageName, String token, IntentSender sender) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeByteArray(apk);
                    data.writeString(packageName);
                    data.writeString(token);
                    sender.writeToParcel(data, 0);
                    remote.transact(TRANSACTION_install, data, reply, 0);
                    reply.readException();
                    return reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }

            @Override
            public String uninstall(String packageName, String token, IntentSender sender) throws RemoteException {
                Parcel data = Parcel.obtain();
                Parcel reply = Parcel.obtain();
                try {
                    data.writeInterfaceToken(DESCRIPTOR);
                    data.writeString(packageName);
                    data.writeString(token);
                    sender.writeToParcel(data, 0);
                    remote.transact(TRANSACTION_uninstall, data, reply, 0);
                    reply.readException();
                    return reply.readString();
                } finally {
                    reply.recycle();
                    data.recycle();
                }
            }
        }
    }
}
