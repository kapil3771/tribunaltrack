package com.tribunaltrack.documents.infra.storage;

import com.tribunaltrack.documents.app.port.ContentInspector;
import com.tribunaltrack.shared.exception.ValidationException;
import org.springframework.stereotype.Component;

@Component public class MagicByteContentInspector implements ContentInspector {
 public String detectMimeType(byte[] b){
  if(starts(b,0x25,0x50,0x44,0x46))return "application/pdf";
  if(starts(b,0xff,0xd8,0xff))return "image/jpeg";
  if(starts(b,0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a))return "image/png";
  if(b.length>=12&&b[4]=='f'&&b[5]=='t'&&b[6]=='y'&&b[7]=='p')return "video/mp4";
  throw new ValidationException("Document content type could not be identified from magic bytes");
 }
 private boolean starts(byte[] b,int... expected){if(b.length<expected.length)return false;for(int i=0;i<expected.length;i++)if((b[i]&0xff)!=expected[i])return false;return true;}
}
