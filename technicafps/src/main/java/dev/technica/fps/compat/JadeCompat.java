package dev.technica.fps.compat;

import dev.technica.fps.FpsConfig;
import dev.technica.fps.client.ClientHud;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Found and loaded by Jade itself. Its tooltip sits where our compass is. */
@WailaPlugin
public final class JadeCompat implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // True stops Jade from drawing.
        registration.addBeforeRenderCallback((box, rect, graphics, accessor) ->
                ClientHud.state().active() && FpsConfig.HIDE_JADE.get());
    }
}
