package com.example.app

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.io.ByteArrayOutputStream




class AuthViewModel : ViewModel(){

    private val auth : FirebaseAuth = FirebaseAuth.getInstance()
    private val _authState = MutableLiveData<AuthState>()
    val authState: LiveData<AuthState> = _authState

    private val storageRef = FirebaseStorage.getInstance().reference
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    private val _usersList = MutableLiveData<List<Map<String, Any>>>()

    init{
        checkAuthState()
        listenToUsers() // da pratim promene kod korisnika
    }


    fun checkAuthState(){ //provera da li korisnik vec postoji u bazi
        if(auth.currentUser==null){
            _authState.value=AuthState.Unauthenticated//ide na signup
        }
        else{
            _authState.value=AuthState.Authenticated
        }
    }

    fun login(email: String, password: String){

        if(email.isEmpty() || password.isEmpty()){
            _authState.value = AuthState.Error("Email or password can not be empty")
            return
        }
        _authState.value = AuthState.Loading//prvo ce biti loading stanje
        auth.signInWithEmailAndPassword(email,password)
            .addOnCompleteListener{task->
                if(task.isSuccessful){//onda smo se ulogovali, ako je task ispunjen
                    _authState.value = AuthState.Authenticated
                }
                else{
                    _authState.value = AuthState.Error(task.exception?.message?:"Something went wrong")
                }
            }
    }

    fun signup(email: String, password: String, firstName: String, lastName:String, phoneNumber: String, profileBitmap: Bitmap?) {
        if (email.isEmpty() || password.isEmpty() || firstName.isEmpty() || phoneNumber.isEmpty()) {
            _authState.value = AuthState.Error("All fields must be filled in.")
            return
        }


        _authState.value = AuthState.Loading

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = auth.currentUser?.uid ?: return@addOnCompleteListener
                    if (profileBitmap != null) {
                        uploadProfileImage(profileBitmap, userId) { success, imageUrl ->
                            if (success && imageUrl != null) {
                                saveUserToFirestore(userId, email, firstName, lastName, phoneNumber, imageUrl)
                            } else {
                                // ako se ne ucita lepo slika, brisem korisnika
                                auth.currentUser?.delete()
                                _authState.value = AuthState.Error("Failed to upload profile image.")
                            }
                        }
                    } else {
                        saveUserToFirestore(userId, email,firstName, lastName, phoneNumber, null)
                    }
                } else {
                    _authState.value = AuthState.Error(task.exception?.message ?: "Something went wrong.")
                }
            }
    }


    private fun uploadProfileImage(bitmap: Bitmap, userId: String, onComplete: (Boolean, String?) -> Unit) {
        val imageRef = storageRef.child("profile_images/$userId.jpg") //

        // Konvertovanje Bitmap u ByteArray
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        val data = baos.toByteArray()

        // Upload slike
        imageRef.putBytes(data)
            .addOnSuccessListener {
                imageRef.downloadUrl.addOnSuccessListener { uri ->
                    onComplete(true, uri.toString())
                }.addOnFailureListener {
                    Log.e("Firebase", "Error fetching download URL")
                    onComplete(false, null)
                }
            }
            .addOnFailureListener {
                Log.e("Firebase", "Image upload failed")
                onComplete(false, null)
            }
    }



    private fun saveUserToFirestore(userId: String, email:String, firstName: String,lastName: String, phoneNumber: String, imageUrl: String?) {
        val user = hashMapOf(
            "email" to email,
            "firstName" to firstName,
            "lastName" to lastName,
            "phoneNumber" to phoneNumber,
            "imageUrl" to imageUrl
        )

        db.collection("users").document(userId).set(user)
            .addOnSuccessListener {
                _authState.value = AuthState.Authenticated
            }
            .addOnFailureListener {
                deleteAuthUser()
                _authState.value = AuthState.Error("Failed to save user data to Firestore.")
            }
    }

    //ako mi nisu sva polja za unos ispunjena kako treba, necu da sacuvam korisnika
    private fun deleteAuthUser() {
        auth.currentUser?.delete()?.addOnCompleteListener {
            if (!it.isSuccessful) {

                println("Failed to delete partially created user: ${it.exception?.message}")
            }
        }
    }

    private fun listenToUsers() {
        db.collection("users")
            .addSnapshotListener { snapshot, exception ->
                if (exception != null) {
                    _authState.value = AuthState.Error("Error fetching users: ${exception.message}")
                    return@addSnapshotListener
                }


                val users = snapshot?.documents?.map { it.data ?: emptyMap() } ?: emptyList()
                _usersList.value = users
            }
    }


    fun signout(){
        auth.signOut()
        _authState.value = AuthState.Unauthenticated //znaci kad se odjavi ide na login
    }

}

sealed class AuthState {
    object Authenticated : AuthState() //kad iz login idem u home
    object Unauthenticated : AuthState() //kad iz login idem u signup
    object Loading : AuthState() //kad se ucitava
    data class Error (val message : String) : AuthState() //kad je neka greska
}


