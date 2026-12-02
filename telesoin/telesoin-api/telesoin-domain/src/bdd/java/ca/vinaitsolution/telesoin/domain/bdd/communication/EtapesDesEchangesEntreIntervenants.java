package ca.vinaitsolution.telesoin.domain.bdd.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Adresse;
import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.LectureDesEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Reaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.RoleDansLeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.ParameterType;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Étapes de « Échanges sécurisés entre intervenants et avec les partenaires » (US-581, CE-01 à CE-15). Identifiants et
 * instants fixes : le domaine n'en tire aucun.
 */
public class EtapesDesEchangesEntreIntervenants {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant NEUF_HEURES = Instant.parse("2027-03-10T14:00:00Z");
    private static final Map<String, String> COMPTES = Map.of("Mme Gagnon", "inf.gagnon", "M. Roy", "inf.roy",
            "Mme Tiers", "inf.tiers");

    private final AtomicLong suivant = new AtomicLong(1);
    private final Supplier<UUID> identifiants = () -> new UUID(581, suivant.getAndIncrement());
    private final List<MessageDEchange> messages = new ArrayList<>();
    private Fil comite;
    private Fil aDeux;
    private Fil equipe;
    private MessageDEchange dernier;
    private AppelDeFil appel;
    private RegleMetierViolee refus;

    @ParameterType("Mme Gagnon|M. Roy|Mme Tiers")
    public String personneDuComite(String nom) {
        return COMPTES.get(nom);
    }

    private static Instant a(int minutes) {
        return NEUF_HEURES.plus(Duration.ofMinutes(minutes));
    }

    private Fil.Creation creation(String par, Instant le) {
        return new Fil.Creation(ICI, par, le, identifiants);
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    private MessageDEchange envoyer(String auteur, String texte, Adresse adresse, int minutes) {
        MessageDEchange message = MessageDEchange.envoyer(new MessageDEchange.Identite(identifiants.get(),
                comite.identifiant(), ICI, auteur, a(minutes)), comite,
                new MessageDEchange.Contenu(texte, adresse, List.of()), messages);
        messages.add(message);
        dernier = message;
        return message;
    }

    @Etantdonné("le comité d'échanges « Plaies complexes » modéré par Mme Gagnon, où M. Roy entre à 10 minutes")
    public void comite() {
        comite = Fil.transverse(creation("inf.gagnon", a(0)), "Plaies complexes");
        comite.inviter(new Fil.Invitation("inf.roy", RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                identifiants.get(), a(10));
    }

    @Etantdonné("{personneDuComite} entre au comité à {int} minutes")
    public void entre(String compte, int minutes) {
        comite.inviter(new Fil.Invitation(compte, RoleDansLeFil.MEMBRE, Optional.empty(), "inf.gagnon"),
                identifiants.get(), a(minutes));
    }

    @Etantdonné("{personneDuComite} écrit {string} dans le comité à {int} minutes")
    public void ecrit(String auteur, String texte, int minutes) {
        envoyer(auteur, texte, Adresse.PUBLIQUE, minutes);
    }

    @Quand("{personneDuComite} répond en privé à {personneDuComite} {string} à {int} minutes")
    public void repondEnPrive(String auteur, String destinataire, String texte, int minutes) {
        tenter(() -> envoyer(auteur, texte, new Adresse(Optional.of(destinataire), Optional.empty()), minutes));
    }

    @Quand("{personneDuComite} corrige son message en {string} à {int} minutes")
    public void corrigeSon(String auteur, String texte, int minutes) {
        dernier.modifier(auteur, texte, a(minutes));
    }

    @Quand("{personneDuComite} corrige le message en {string} à {int} minutes")
    public void corrigeLe(String auteur, String texte, int minutes) {
        tenter(() -> dernier.modifier(auteur, texte, a(minutes)));
    }

    @Quand("{personneDuComite} supprime le message à {int} minutes")
    public void supprime(String par, int minutes) {
        dernier.supprimer(par, comite.estModerateur(par, a(minutes)), a(minutes));
    }

    @Quand("M. Roy a reçu le message et Mme Tiers l'a lu")
    public void accuses() {
        // Les accusés sont relevés plus bas : ils ne sont pas portés par le message, mais à côté de lui.
    }

    @Quand("on réagit {string}")
    public void reagit(String code) {
        tenter(() -> Reaction.de(code));
    }

    @Quand("{personneDuComite} invite {personneDuComite} au comité à {int} minutes")
    public void invite(String par, String compte, int minutes) {
        tenter(() -> comite.inviter(new Fil.Invitation(compte, RoleDansLeFil.MEMBRE, Optional.empty(), par),
                identifiants.get(), a(minutes)));
    }

    @Quand("{personneDuComite} invite le partenaire « {word} » comme modérateur à {int} minutes")
    public void invitePartenaire(String par, String compte, int minutes) {
        tenter(() -> comite.inviter(new Fil.Invitation(compte, RoleDansLeFil.MODERATEUR,
                Optional.of(new UUID(581, 999)), par), identifiants.get(), a(minutes)));
    }

    @Quand("{personneDuComite} quitte le comité à {int} minutes")
    public void quitteLeComite(String compte, int minutes) {
        tenter(() -> comite.retirer(compte, compte, a(minutes)));
    }

    @Etantdonné("un fil à deux entre M. Roy et Mme Gagnon")
    public void filADeux() {
        aDeux = Fil.aDeux(creation("inf.roy", a(0)), "inf.gagnon");
    }

    @Quand("{personneDuComite} archive le fil à deux à {int} minutes")
    public void archive(String par, int minutes) {
        aDeux.archiver(par, a(minutes));
    }

    @Etantdonné("{personneDuComite} lance un appel du comité à {int} minutes")
    public void lance(String par, int minutes) {
        appel = AppelDeFil.lancer(new AppelDeFil.Lancement(identifiants.get(), comite.identifiant(), ICI, par,
                a(minutes), false), comite);
    }

    @Quand("{personneDuComite} rejoint l'appel à {int} minutes")
    public void rejoint(String compte, int minutes) {
        appel.rejoindre(compte, a(minutes));
    }

    @Quand("{personneDuComite} quitte l'appel à {int} minutes")
    public void quitteLAppel(String compte, int minutes) {
        appel.quitter(compte, a(minutes));
    }

    @Quand("on constate l'appel à {int} minutes")
    public void constate(int minutes) {
        appel.expirerSi(a(minutes));
    }

    @Quand("le groupe de l'équipe « SAD Est » se compose de {string}")
    public void equipe(String membres) {
        equipe = Fil.dEquipe(creation("systeme", a(0)), new IdentifiantEquipe(new UUID(581, 500)), "SAD Est")
                .composeDe(new LinkedHashSet<>(Arrays.asList(membres.split("\\|"))));
    }

    @Alors("{personneDuComite} lit dans le comité {string} seulement")
    public void lit(String lecteur, String texte) {
        assertThat(messages.stream().filter(message -> comite.dansLaPortee(lecteur, message))
                .map(MessageDEchange::texte)).containsExactly(texte);
    }

    @Alors("{personneDuComite} ne lit rien dans le comité")
    public void neLitRien(String lecteur) {
        assertThat(messages).noneMatch(message -> comite.dansLaPortee(lecteur, message));
    }

    @Alors("l'échange est refusé : {string}")
    public void refuse(String attendu) {
        assertThat(refus).as("un refus était attendu").isNotNull();
        assertThat(refus.getMessage()).isEqualTo(attendu);
    }

    @Alors("le message en vigueur dit {string}, et ses versions sont {string}")
    public void versions(String texte, String versions) {
        assertThat(dernier.texte()).isEqualTo(texte);
        assertThat(dernier.versions()).extracting(VersionDuTexte::texte).containsExactly(versions.split("\\|"));
    }

    @Alors("le message est supprimé par {string}, sa place gardée")
    public void supprimePar(String par) {
        assertThat(messages).contains(dernier);
        assertThat(dernier.suppression()).get().extracting(suppression -> suppression.par()).isEqualTo(par);
        assertThat(LectureDesEchanges.apercu(dernier)).isEmpty();
    }

    @Alors("{personneDuComite} a {int} message non lu dans le comité")
    public void nonLus(String lecteur, int attendu) {
        assertThat(LectureDesEchanges.nonLus(comite, lecteur, messages, Set.of())).isEqualTo(attendu);
    }

    @Alors("l'acheminement compte {int} destinataires, {int} reçus et {int} lu")
    public void acheminement(int destinataires, int recus, int lus) {
        assertThat(LectureDesEchanges.acheminement(comite, dernier, Set.of("inf.roy"), Set.of("inf.tiers")))
                .satisfies(acheminement -> {
                    assertThat(acheminement.destinataires()).isEqualTo(destinataires);
                    assertThat(acheminement.recus()).isEqualTo(recus);
                    assertThat(acheminement.lus()).isEqualTo(lus);
                });
    }

    @Alors("le fil à deux entre Mme Gagnon et M. Roy est celui-là")
    public void celuiLa() {
        assertThat(Fil.filADeux(List.of(comite, aDeux), "inf.gagnon", "inf.roy", a(1))).contains(aDeux);
    }

    @Alors("aucun fil à deux actif ne relie M. Roy et Mme Gagnon")
    public void aucun() {
        assertThat(Fil.filADeux(List.of(aDeux), "inf.roy", "inf.gagnon", a(31))).isEmpty();
    }

    @Alors("l'appel est {string}, {int} secondes parlées")
    public void appel(String etat, int secondes) {
        assertThat(appel.etat().name()).isEqualTo(etat);
        assertThat(appel.duree().map(Duration::toSeconds).orElse(0L)).isEqualTo(secondes);
    }

    @Alors("M. Roy et Mme Gagnon participent au groupe d'équipe")
    public void participent() {
        assertThat(equipe.participantsA(a(5))).containsExactly("inf.roy", "inf.gagnon");
    }
}
