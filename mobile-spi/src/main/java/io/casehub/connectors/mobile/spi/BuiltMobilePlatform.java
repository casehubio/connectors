package io.casehub.connectors.mobile.spi;

import java.util.Set;

record BuiltMobilePlatform(
        String id,
        Set<Class<?>> supported,
        MobilePlatform.Sms sms,
        MobilePlatform.VoiceCall voiceCall,
        MobilePlatform.VoiceCallControl voiceCallControl,
        MobilePlatform.Voicemail voicemail,
        MobilePlatform.Messaging messaging,
        MobilePlatform.NumberInfo numberInfo,
        MobilePlatform.NumberProvisioning numberProvisioning) implements MobilePlatform {

    @Override
    public boolean supports(Class<?> capability) {
        return supported.contains(capability);
    }

    @Override
    public NumberInfo numberInfo() {
        return numberProvisioning != NoOpMobilePlatform.NO_OP_NUMBER_PROVISIONING
                ? numberProvisioning : numberInfo;
    }
}
