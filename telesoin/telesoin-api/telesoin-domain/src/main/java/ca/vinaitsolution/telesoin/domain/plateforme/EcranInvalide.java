package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** US-105 — écran déclaré deux fois, ou rattaché à un module que le catalogue ne connaît pas. */
public class EcranInvalide extends RegleMetierViolee {
    public EcranInvalide(String message) {
        super(message);
    }
}
