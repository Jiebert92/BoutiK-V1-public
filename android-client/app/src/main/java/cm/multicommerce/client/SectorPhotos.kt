package cm.multicommerce.client
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import java.io.InputStream
/** Imported only on the database worker. Normalisation strips external metadata. */
object SectorPhotos {
 /** VF-5: [maxDimension] borne la plus grande dimension conservée — 1600 px
  * pour les photos d'articles (comportement historique), 1200 px pour les
  * justificatifs et documents, dont seule la lisibilité compte. */
 fun normalise(input: InputStream,maxDimension: Int=1600): ByteArray {
  val output=ByteArrayOutputStream();val buffer=ByteArray(8192);var total=0
  while(true){val n=input.read(buffer);if(n<0)break;if(n==0)continue;total+=n;checkRule(total<=8*1024*1024,"SECTOR_PHOTO_SIZE");output.write(buffer,0,n)}
  val raw=output.toByteArray();val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true};BitmapFactory.decodeByteArray(raw,0,raw.size,bounds)
  checkRule(bounds.outWidth in 1..20000 && bounds.outHeight in 1..20000,"SECTOR_PHOTO_FORMAT")
  var sample=1;while(bounds.outWidth/sample>maxDimension || bounds.outHeight/sample>maxDimension)sample*=2
  val bitmap=BitmapFactory.decodeByteArray(raw,0,raw.size,BitmapFactory.Options().apply {inSampleSize=sample}) ?: error("SECTOR_PHOTO_FORMAT")
  return try {val encoded=ByteArrayOutputStream();checkRule(bitmap.compress(Bitmap.CompressFormat.JPEG,85,encoded),"SECTOR_PHOTO_FORMAT");encoded.toByteArray().also {checkRule(it.size<=2*1024*1024,"SECTOR_PHOTO_SIZE")}} finally {bitmap.recycle();raw.fill(0)}
 }
}
