package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.ManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;

/** Compose le manifeste du module SAD et le publie à la plateforme VHP (US-639, écart G-2). */
public class PublierLeManifesteVhp {

    private final ComposerLeManifesteVhp composer;
    private final PublicationDuManifesteVhp publication;

    public PublierLeManifesteVhp(ComposerLeManifesteVhp composer, PublicationDuManifesteVhp publication) {
        this.composer = composer;
        this.publication = publication;
    }

    public record Bilan(ManifesteVhp manifeste, PublicationDuManifesteVhp.Resultat resultat) {
    }

    public Bilan executer() {
        ManifesteVhp manifeste = composer.composer();
        return new Bilan(manifeste, publication.publier(manifeste));
    }
}
