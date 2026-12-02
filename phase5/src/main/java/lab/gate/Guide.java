package lab.gate;
// Face position hint for the on-screen oval. No left/right: the preview is mirrored and those words were
// misread in testing. Only hints the person can act on without ambiguity.
final class Guide {
 enum Hint { NONE, OK, CLOSER, FARTHER, CENTRE }
 static Hint hint(float x,float y,float w,float h,int frameW,int frameH){ if(w<=0||h<=0||frameW<=0||frameH<=0) return Hint.NONE;
  float ratio=Math.min(w,h)/Math.min(frameW,frameH); if(ratio<0.25f) return Hint.CLOSER; if(ratio>0.80f) return Hint.FARTHER;
  float cx=(x+w/2)/frameW, cy=(y+h/2)/frameH; return Math.abs(cx-0.5f)>0.2f||Math.abs(cy-0.5f)>0.2f?Hint.CENTRE:Hint.OK; }
}
