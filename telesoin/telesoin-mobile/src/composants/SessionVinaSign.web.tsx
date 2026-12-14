import { createElement, useEffect, useRef } from 'react';
import { View, useWindowDimensions } from 'react-native';

import { AvisVinaSign, SessionSurPlace, avisDuMessage, hauteurDeLaSession, verifierLAdresse }
  from '../intervenant/signature-sur-place';
import { theme } from '../theme';

/**
 * La session de VinaSign dans le rendu web de l'application (ADR-0262) : une iframe, comme l'écran web (ADR-0209).
 * Seuls sont écoutés les avis venus de l'origine de VinaSign **et** de l'iframe créée; aucun n'est cru sur parole.
 */
export function SessionVinaSign({ session, titre, surAvis }: {
  readonly session: SessionSurPlace;
  readonly titre: string;
  readonly surAvis: (avis: AvisVinaSign) => void;
}) {
  const cadre = useRef<HTMLIFrameElement | null>(null);
  const rappel = useRef(surAvis);
  const hauteur = hauteurDeLaSession(useWindowDimensions().height);
  rappel.current = surAvis;

  useEffect(() => {
    const origine = verifierLAdresse(session.adresse, session.origine);
    const ecouter = (evenement: MessageEvent) => {
      const avis = avisDuMessage(evenement.data);
      if (avis && evenement.origin === origine && evenement.source === cadre.current?.contentWindow) {
        rappel.current(avis);
      }
    };
    window.addEventListener('message', ecouter);
    return () => window.removeEventListener('message', ecouter);
  }, [session.adresse, session.origine]);

  return (
    <View style={{ width: '100%', height: hauteur }}>
      {createElement('iframe', {
        ref: cadre,
        src: session.adresse,
        title: titre,
        // L'interface du signataire lit l'origine de la page parente dans le référent quand ancestorOrigins manque.
        referrerPolicy: 'origin',
        allow: '',
        'data-testid': 'session-vinasign',
        style: { width: '100%', height: '100%', boxSizing: 'border-box', border: `2px solid ${theme.bordureControle}`,
          borderRadius: theme.rayon, background: theme.surface },
      })}
    </View>
  );
}
