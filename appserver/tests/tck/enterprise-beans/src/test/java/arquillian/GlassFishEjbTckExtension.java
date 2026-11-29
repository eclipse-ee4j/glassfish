package arquillian;

import org.jboss.arquillian.core.spi.LoadableExtension;
import org.jboss.arquillian.core.spi.LoadableExtension.ExtensionBuilder;
import org.jboss.arquillian.test.spi.enricher.resource.ResourceProvider;

public class GlassFishEjbTckExtension implements LoadableExtension {
    @Override
    public void register(ExtensionBuilder builder) {
        builder.service(ResourceProvider.class, GlassFishEjbTckXmlProcessor.class);
        builder.observer(GlassFishEjbTckXmlProcessor.class);
    }
}
