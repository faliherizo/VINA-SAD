package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.util.List;

/**
 * Fiche d'un modèle d'objet connecté — la réponse point par point à la section 9 de l'avis.
 *
 * <p>L'avis énumère vingt-trois renseignements à fournir pour chaque appareil proposé. Les porter
 * dans un document séparé garantit qu'ils divergeront du comportement réel : le jour où un appareil
 * change de protocole, le décodeur change et la fiche ne suit pas. Ils sont donc <strong>déclarés
 * ici, à côté du décodeur qu'ils décrivent</strong>, et le catalogue exposé à l'écran est engendré
 * depuis ce modèle — non recopié.
 *
 * <p>Ce que la fiche ne prétend pas être : une garantie d'homologation. Le statut auprès de Santé
 * Canada est déclaratif et doit être confirmé auprès du fabricant avant tout déploiement clinique.
 * Un champ affirmant « homologué » sans référence vérifiable serait pire qu'un champ vide — il
 * dispenserait de poser la question.
 */
public record ModeleAppareil(
        String code,
        String fabricant,
        String modele,
        FamilleAppareil famille,
        StatutCommercial statutCommercial,
        String homologationSanteCanada,
        List<Parametre> parametresRecueillis,
        String precision,
        Duration frequenceDeCollecte,
        ProtocoleTransport protocole,
        FormatMessage format,
        String connectivite,
        boolean fonctionneHorsConnexion,
        int mesuresMemorisees,
        Duration autonomie,
        String appariement,
        String consommables,
        String installation,
        String entretien,
        String desinfection,
        Duration dureeDeVie,
        String miseAJourMicrologiciel,
        String cybersecurite,
        String optionSansTelephone) {

    /**
     * Une étape de la mise en service, telle qu'on la lit à l'écran.
     *
     * @param rang    numéro d'ordre — la mise en service ne se fait pas dans le désordre
     * @param intitule ce qu'il y a à faire
     * @param detail   pourquoi, ou ce qu'on vérifie pour savoir que c'est fait
     */
    public record EtapeDeMiseEnService(int rang, String intitule, String detail) {
    }

    /**
     * Procédure de mise en service, déduite de ce que le modèle déclare.
     *
     * <p>Déduite, et non rédigée à part : une procédure recopiée à côté de la fiche dérive au
     * premier changement de protocole, et personne ne s'en aperçoit — on continue de suivre des
     * instructions qui ne correspondent plus à l'appareil. Ici, un modèle qui cesse d'exiger une
     * passerelle perd l'étape correspondante le jour même.
     *
     * <p>Elle est rendue à l'écran des objets connectés, sous la fiche du modèle : c'est là qu'on
     * la cherche, au moment de brancher l'appareil chez quelqu'un.
     */
    public List<EtapeDeMiseEnService> miseEnService() {
        List<EtapeDeMiseEnService> etapes = new java.util.ArrayList<>();

        etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                "Entrer l'appareil au parc",
                "Son numéro de série et ce code de modèle (« %s ») : c'est ce code qui dit à la "
                        .formatted(code)
                        + "plateforme comment lire ses trames."));

        if (!consommables.isBlank()) {
            etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                    "Préparer l'appareil", consommables));
        }

        if (protocole.exigeUnePasserelle()) {
            etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                    "Installer la passerelle au domicile",
                    "Cet appareil ne joint pas le réseau seul : %s".formatted(connectivite)));
        }

        etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                "Apparier l'appareil à l'usager", appariement));

        if (!installation.isBlank() && !"Aucune".equalsIgnoreCase(installation.trim())) {
            etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                    "Installer chez la personne", installation));
        }

        etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                "Vérifier qu'une première mesure arrive",
                "Faire une mesure devant la personne, puis la retrouver à son dossier. Sans cette "
                        + "vérification, on quitte le domicile sans savoir si l'appareil transmet — "
                        + "et le silence se confond alors avec l'absence de mesure."));

        etapes.add(new EtapeDeMiseEnService(etapes.size() + 1,
                "Au retrait : clôturer l'appairage",
                "Sans quoi les mesures suivantes iraient au dossier de la personne précédente. "
                        + desinfection));

        return List.copyOf(etapes);
    }

    /**
     * Ce que la plateforme attend de ses trames, en une phrase lisible.
     *
     * <p>Le protocole dit comment la trame arrive, le format comment elle se lit : les deux sont
     * indépendants, et les confondre oblige à réécrire un décodeur chaque fois qu'un fabricant
     * change de transport sans changer ses données.
     */
    public String contratDeDonnees() {
        return "%s ; charge lue comme : %s".formatted(protocole.libelle(), format.libelle());
    }

    public ModeleAppareil {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.code-modele-obligatoire",
                    "Le code du modèle est obligatoire.");
        }
        if (fabricant == null || fabricant.isBlank() || modele == null || modele.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.fabricant-modele-exiges-section-9-avis",
                    "Le fabricant et le modèle sont exigés par la section 9 de l'avis.");
        }
        if (famille == null || protocole == null || format == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-declare-toujours-famille-protocole-format-message",
                    "Un modèle déclare toujours sa famille, son protocole et son format de message.");
        }
        parametresRecueillis = parametresRecueillis == null ? List.of()
                : List.copyOf(parametresRecueillis);
        if (parametresRecueillis.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appareil-qui-recueille-aucun-parametre-rien-transmettre",
                    "Un appareil qui ne recueille aucun paramètre n'a rien à transmettre.");
        }
        // La mémoire de retransmission n'a de sens que si l'appareil peut fonctionner hors ligne :
        // annoncer l'un sans l'autre décrit un appareil qui perd ses mesures en silence.
        if (fonctionneHorsConnexion && mesuresMemorisees <= 0) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appareil-annonce-comme-fonctionnant-hors-connexion-doit",
                    "Un appareil annoncé comme fonctionnant hors connexion doit déclarer combien de "
                            + "mesures il mémorise avant de les retransmettre.");
        }
        code = code.trim().toUpperCase();
    }

    /** Statut commercial demandé par la section 9. */
    public enum StatutCommercial {
        COMMERCIALISE("Commercialisé"),
        PREPRODUCTION("Préproduction"),
        FIN_DE_VIE_ANNONCEE("Fin de vie annoncée");

        private final String libelle;

        StatutCommercial(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    /**
     * L'appareil convient-il à un usager sans téléphone intelligent ni Wi-Fi ?
     *
     * <p>Question posée explicitement par l'avis, et déterminante : c'est elle qui décide si
     * l'établissement doit livrer une passerelle cellulaire avec l'appareil, ou si l'appareil se
     * suffit à lui-même.
     */
    public boolean convientSansTelephone() {
        return !protocole.exigeUnePasserelle();
    }

    /** Le modèle peut-il alimenter ce paramètre ? */
    public boolean recueille(Parametre parametre) {
        return parametresRecueillis.contains(parametre);
    }
}
