package arquillian;

import org.glassfish.main.test.tck.runner.GlassfishTckExtension;
import org.jboss.arquillian.core.spi.LoadableExtension.ExtensionBuilder;
import org.jboss.arquillian.test.spi.enricher.resource.ResourceProvider;

public class GlassFishEjbTckExtension extends GlassfishTckExtension {
    @Override
    public void register(ExtensionBuilder builder) {
        builder.service(ResourceProvider.class, GlassFishEjbTckXmlProcessor.class);
        builder.observer(GlassFishEjbTckXmlProcessor.class);
    }
}
